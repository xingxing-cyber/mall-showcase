package com.yourname.mall.module.ai.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.module.admin.service.OperationLog;
import com.yourname.mall.module.ai.entity.ModelConfig;
import com.yourname.mall.module.ai.mapper.ModelSettingsMapper;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import com.yourname.mall.module.guard.service.AiGuard;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.util.*;

import static java.nio.charset.StandardCharsets.UTF_8;

@Service
@RequiredArgsConstructor
public class ModelSettings {
    private final ModelSettingsMapper mapper;
    private final OperationLog logs;
    private final AiGuard guard;
    @Value("${spring.ai.openai.api-key:disabled}") private String initialKey;
    @Value("${spring.ai.openai.base-url}") private String initialUrl;
    @Value("${spring.ai.openai.chat.options.model}") private String initialModel;
    @Value("${MALL_AI_SETTINGS_SECRET:}") private String settingsSecret;
    @Value("${mall.jwt.secret}") private String jwtSecret;

    public enum Kind { CHAT, EMBEDDING }
    public record Input(@NotNull Boolean enabled, @NotNull @Size(max=512) String endpoint,
                        @NotNull @Size(max=128) String model, @Size(max=4096) String apiKey, Long id) {
        @Override public String toString() { return "ModelSettings.Input[redacted]"; }
    }
    public record Edit(@NotBlank @Size(max=48) String label, @NotNull Kind kind, @NotNull Boolean enabled,
                       @NotBlank @Size(max=512) String endpoint, @NotBlank @Size(max=128) String model,
                       @Size(max=4096) String apiKey,
                       @NotNull @DecimalMin("0") @DecimalMax("2") @Digits(integer=1,fraction=2) BigDecimal temperature,
                       @NotNull @Min(1) @Max(32768) Integer maxTokens, @NotNull @Min(1) @Max(60) Integer timeoutSeconds,
                       @PositiveOrZero @Digits(integer=6,fraction=6) BigDecimal inputRate,
                       @PositiveOrZero @Digits(integer=6,fraction=6) BigDecimal outputRate) {
        @Override public String toString() { return "ModelSettings.Edit[redacted]"; }
    }
    public record Profile(long id, String label, Kind kind, boolean enabled, String endpoint, String model,
                          boolean managed, boolean hasKey, BigDecimal temperature, int maxTokens, int timeoutSeconds,
                          BigDecimal inputRate, BigDecimal outputRate, @JsonIgnore String encryptedKey) {
        @Override public String toString() { return "Profile #"+id; }
    }
    public record Routing(@NotNull Long primaryId, Long backupId) {}
    public record Plan(Profile primary, Profile backup) {}
    public record Catalog(Routing routing,List<Profile> profiles) {}

    static BusinessException invalid(String message) { return BusinessException.of(ResultCode.PARAM_ERROR,message); }
    private boolean hasInitialKey(String endpoint) {
        return !endpoint.isBlank() && endpoint.equals(initialUrl) && !initialKey.isBlank() && !initialKey.equals("disabled");
    }
    private Routing routing(boolean lock) {
        var route = mapper.routing(lock);
        return new Routing(route.primaryId(),route.backupId());
    }
    private Profile profile(ModelConfig row) {
        boolean managed = row.isManaged();
        String endpoint = managed ? row.getEndpoint() : initialUrl.equals("https://unconfigured.invalid") ? "" : initialUrl;
        String encrypted = row.getEncryptedKey();
        boolean hasKey = !encrypted.isEmpty() || (row.getId()==1 && hasInitialKey(endpoint));
        return new Profile(row.getId(),row.getLabel(),Kind.valueOf(row.getKind()),hasKey && (!managed || row.isEnabled()),
                endpoint,managed ? row.getModel() : initialModel,managed,hasKey,row.getTemperature(),
                row.getMaxTokens(),row.getTimeoutSeconds(),row.getInputRate(),row.getOutputRate(),encrypted);
    }
    private Profile find(long id) {
        var row = mapper.selectById(id);
        if (row==null) throw invalid("模型不存在，请刷新列表");
        return profile(row);
    }
    @Transactional(readOnly=true)
    public Catalog catalog() {
        return new Catalog(routing(false),mapper.catalog().stream().map(this::profile).toList());
    }
    @Transactional(readOnly=true)
    public Profile view() { return find(routing(false).primaryId); }
    @Transactional(readOnly=true)
    public Plan plan() {
        var route = routing(false);
        var primary = find(route.primaryId);
        if (!primary.enabled) throw BusinessException.of(ResultCode.AI_DISABLED,"客服尚未配置或已停用，请联系管理员");
        var backup = route.backupId==null ? null : find(route.backupId);
        return new Plan(primary,backup!=null && backup.enabled ? backup : null);
    }
    public Profile testProfile(Long id) {
        var profile = id==null ? view() : find(id);
        if (!profile.enabled) throw invalid("请先启用并保存模型");
        return profile;
    }

    // 只有部署者指定的原地址允许本地服务，网页添加的地址仅接受公网 HTTPS，禁止内嵌凭证和参数。
    private void validateEndpoint(String url) {
        try {
            URI uri = URI.create(url);
            if (uri.getHost()==null || uri.getRawUserInfo()!=null || uri.getRawQuery()!=null || uri.getRawFragment()!=null
                    || !uri.normalize().equals(uri) || uri.getPort()>65535) throw invalid("请填写服务根地址，不含认证信息或参数");
            if (url.equals(initialUrl) && Set.of("http","https").contains(uri.getScheme())) return;
            if (!"https".equals(uri.getScheme())) throw invalid("新增服务地址需要使用 HTTPS");
            for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
                byte[] ip = address.getAddress();
                if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                        || address.isSiteLocalAddress() || address.isMulticastAddress()
                        || (ip.length==16 && (ip[0]&0xfe)==0xfc) || (ip.length==4 && ip[0]==100 && (ip[1]&0xc0)==64))
                    throw invalid("内网模型请由部署者在启动配置中指定");
            }
        } catch (IllegalArgumentException | UnknownHostException ex) { throw invalid("模型服务地址无效或无法解析"); }
    }

    // GCM 将密钥与目标地址绑定；数据表只写入随机 nonce 和密文。
    private String crypt(String value,String endpoint,boolean encrypt) {
        try {
            String secret = settingsSecret.isBlank() ? jwtSecret : settingsSecret;
            byte[] key = MessageDigest.getInstance("SHA-256").digest(("mall/settings/ai/v1:"+secret).getBytes(UTF_8));
            byte[] nonce = new byte[12];
            byte[] input;
            if (encrypt) {
                new SecureRandom().nextBytes(nonce);
                input = value.getBytes(UTF_8);
            } else {
                var bytes = ByteBuffer.wrap(Base64.getDecoder().decode(value));
                bytes.get(nonce);
                input = new byte[bytes.remaining()];
                bytes.get(input);
            }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(encrypt ? Cipher.ENCRYPT_MODE : Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,nonce));
            cipher.updateAAD(endpoint.getBytes(UTF_8));
            byte[] output = cipher.doFinal(input);
            if (!encrypt) return new String(output,UTF_8);
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(12+output.length).put(nonce).put(output).array());
        } catch (GeneralSecurityException | RuntimeException ex) { throw invalid("无法读取或保存模型密钥，请重新填写"); }
    }

    private void write(Long id, Edit data, Profile old) {
        String endpoint = data.endpoint.strip().replaceFirst("/+$","").replaceFirst("/v1(/chat/completions|/embeddings)?$","");
        String model = data.model.strip();
        String key = Objects.toString(data.apiKey,"").strip();
        boolean same = old!=null && endpoint.equals(old.endpoint);
        if (!endpoint.isEmpty() && (data.enabled || !same)) validateEndpoint(endpoint);
        if (!same && key.isEmpty() && !endpoint.isEmpty()) throw invalid("新增模型或更换地址必须输入密钥");
        if (!key.isEmpty() && (endpoint.isEmpty() || !key.matches("[!-~]+"))) throw invalid("请检查服务地址和密钥格式");
        String encrypted = !key.isEmpty() ? crypt(key,endpoint,true) : same ? old.encryptedKey : "";
        boolean inherited = Objects.equals(id,1L) && hasInitialKey(endpoint);
        if (data.enabled && (model.isEmpty() || endpoint.isEmpty() || (encrypted.isEmpty() && !inherited)))
            throw invalid("启用模型需完整填写地址、模型和密钥");
        if (data.kind==Kind.CHAT && (data.inputRate==null)!=(data.outputRate==null)) throw invalid("请同时填写输入、输出单价，或全部留空");
        var outputRate = data.kind==Kind.CHAT ? data.outputRate : BigDecimal.ZERO;
        var row = new ModelConfig();
        row.setId(id);
        row.setLabel(data.label.strip());
        row.setKind(data.kind.name());
        row.setManaged(true);
        row.setEnabled(data.enabled);
        row.setEndpoint(endpoint);
        row.setModel(model);
        row.setEncryptedKey(encrypted);
        row.setTemperature(data.temperature);
        row.setMaxTokens(data.maxTokens);
        row.setTimeoutSeconds(data.timeoutSeconds);
        row.setInputRate(data.inputRate);
        row.setOutputRate(outputRate);
        if (id==null) {
            mapper.insert(row);
            id = row.getId();
        } else {
            if (old.kind!=data.kind) throw invalid("模型类型不能修改");
            mapper.updateById(row);
            if (!data.enabled) mapper.clearBackup(id);
        }
        logs.record("AI 管理",old==null?"新增模型":"修改模型","模型 #"+id+(data.enabled?" · 启用":" · 停用"));
    }

    // 旧版系统设置只编辑当前默认模型，保留高级参数。所有写操作先锁路由行，避免删除和选用并发。
    @Transactional
    public void save(Input input) {
        var c = find(routing(true).primaryId);
        if (input.id!=null && input.id!=c.id) throw invalid("默认模型已更换，请刷新后重试");
        boolean changed = !input.model.strip().equals(c.model) || !input.endpoint.strip().equals(c.endpoint);
        write(c.id,new Edit(c.label,c.kind,input.enabled,input.endpoint,input.model,input.apiKey,c.temperature,c.maxTokens,
                c.timeoutSeconds,changed?null:c.inputRate,changed?null:c.outputRate),c);
    }
    @Transactional
    public void edit(Long id,Edit data) {
        routing(true);
        write(id,data,id==null?null:find(id));
    }
    @Transactional
    public void select(Routing next) {
        routing(true);
        if (next.primaryId.equals(next.backupId)) throw invalid("默认模型和备用模型不能相同");
        for (Long id : new Long[]{next.primaryId,next.backupId}) {
            if (id==null) continue;
            Profile profile = find(id);
            if (profile.kind!=Kind.CHAT || !profile.enabled) throw invalid("请选择已启用的对话模型");
        }
        mapper.route(next.primaryId, next.backupId);
        logs.record("AI 管理","切换客服模型","默认 #"+next.primaryId+(next.backupId==null?" · 无备用":" · 备用 #"+next.backupId));
    }
    @Transactional
    public void remove(long id) {
        var route = routing(true);
        if (id==1 || id==route.primaryId || Objects.equals(id,route.backupId)) throw invalid("启动配置、默认和备用模型不可删除");
        if (mapper.deleteById(id)==0) throw invalid("模型不存在");
        logs.record("AI 管理","删除模型","模型 #"+id);
    }
    @Transactional
    public void restore() {
        routing(true);
        mapper.defaultRoute();
        mapper.resetDefault();
        logs.record("AI 管理","恢复客服配置","使用启动配置，取消备用");
    }
    String key(Profile c) {
        validateEndpoint(c.endpoint);
        if (!c.encryptedKey.isEmpty()) return crypt(c.encryptedKey,c.endpoint,false);
        if (c.id==1 && hasInitialKey(c.endpoint)) return initialKey;
        throw invalid("请重新填写密钥");
    }
    ChatClient client(Profile c) {
        // 启动配置和后台配置使用同一外呼过滤器，工具续轮与切换备用均不能绕过额度。
        var api = OpenAiApi.builder().baseUrl(c.endpoint).apiKey(key(c))
                .webClientBuilder(WebClient.builder().filter(guard.modelFilter())).build();
        var model = OpenAiChatModel.builder().openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(c.model).temperature(c.temperature.doubleValue()).build()).build();
        return ChatClient.create(model);
    }
}
