package com.yourname.mall.module.agent.controller;

import com.yourname.mall.common.result.Result;
import com.yourname.mall.module.agent.dto.AgentConfig;
import com.yourname.mall.module.agent.dto.ToolCall;
import com.yourname.mall.module.agent.service.AgentDebugService;
import com.yourname.mall.module.agent.service.AgentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin/agents")
public class AgentController {
    private final AgentService agents;
    private final AgentDebugService debug;

    @PostMapping("/tools/test")
    public Result<?> test(@Valid @RequestBody ToolCall call) {
        return Result.success(debug.standalone(call));
    }

    @GetMapping
    public Result<?> center() { return Result.success(agents.center()); }

    @PostMapping
    public Result<Long> create(@Valid @RequestBody AgentConfig config) {
        return Result.success(agents.create(config));
    }

    @PutMapping("/{id}")
    public Result<Void> save(@PathVariable long id, @Valid @RequestBody AgentConfig.Edit input) {
        agents.save(id,input);
        return Result.success();
    }

    @GetMapping("/{id}/versions")
    public Result<?> versions(@PathVariable long id, @RequestParam(defaultValue="2147483648") long before) {
        return Result.success(agents.versions(id,before));
    }

    @PostMapping("/{id}/publish")
    public Result<Void> publish(@PathVariable long id, @Valid @RequestBody AgentConfig.Change input) {
        agents.publish(id,input.revision(),null);
        return Result.success();
    }

    @PostMapping("/{id}/rollback/{version}")
    public Result<Void> rollback(@PathVariable long id, @PathVariable int version,
                                 @Valid @RequestBody AgentConfig.Change input) {
        agents.publish(id,input.revision(),version);
        return Result.success();
    }

    @PutMapping("/{id}/storefront")
    public Result<Void> storefront(@PathVariable long id, @Valid @RequestBody AgentConfig.Switch input) {
        agents.storefront(id,input);
        return Result.success();
    }

    @PutMapping("/{id}/enabled")
    public Result<Void> toggle(@PathVariable long id, @Valid @RequestBody AgentConfig.Switch input) {
        agents.toggle(id,input);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable long id, @RequestParam long revision) {
        agents.delete(id,revision);
        return Result.success();
    }

    @PostMapping("/preview")
    public Result<?> preview(@Valid @RequestBody AgentConfig.Preview input) {
        return Result.success(debug.preview(input));
    }

    @PostMapping("/{id}/debug")
    public Result<?> debug(@PathVariable long id, @Valid @RequestBody AgentConfig.Debug input) {
        return Result.success(debug.published(id,input));
    }
}
