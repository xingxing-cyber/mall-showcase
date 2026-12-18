package com.yourname.mall.module.user.service;

import com.yourname.mall.common.exception.BusinessException;
import com.yourname.mall.common.result.ResultCode;
import com.yourname.mall.common.util.JwtUtil;
import com.yourname.mall.module.user.dto.LoginDTO;
import com.yourname.mall.module.user.dto.RegisterDTO;
import com.yourname.mall.module.user.entity.User;
import com.yourname.mall.module.user.mapper.RoleMapper;
import com.yourname.mall.module.user.mapper.UserMapper;
import com.yourname.mall.module.user.vo.UserVO;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AccountVersion versions;
    private final RoleMapper roles;

    public String role(User user) {
        if ("admin".equalsIgnoreCase(user.getUsername())) return "ADMIN";
        return roles.role(user.getId());
    }

    /**
     * 注册。
     *
     * 注意：用户名唯一性靠数据库唯一索引兜底，
     * 这里先查一次只是为了给出友好提示，真正防并发重复靠 uk_username。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long register(RegisterDTO dto) {
        if ("admin".equalsIgnoreCase(dto.getUsername())) {
            throw BusinessException.of(ResultCode.USERNAME_EXISTS, "用户名已保留");
        }
        Long exists = userMapper.selectCount(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, dto.getUsername()));
        if (exists != null && exists > 0) {
            throw BusinessException.of(ResultCode.USERNAME_EXISTS, "用户名已存在");
        }

        User user = new User();
        user.setUsername(dto.getUsername());
        // ★ 必须加密，绝不存明文
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname() == null || dto.getNickname().isBlank()
                ? dto.getUsername() : dto.getNickname());
        user.setPhone(dto.getPhone());
        user.setStatus(0);

        try {
            userMapper.insert(user);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // 并发注册同一用户名，唯一索引兜住了
            throw BusinessException.of(ResultCode.USERNAME_EXISTS, "用户名已存在");
        }
        return user.getId();
    }

    /** 登录，返回 token + 用户信息 */
    @Transactional(readOnly = true)
    public Map<String, Object> login(LoginDTO dto) {
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, dto.getUsername()));

        // ★ 统一提示"用户名或密码错误"，不要分别提示，否则等于告诉攻击者哪个用户名存在
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            throw BusinessException.of(ResultCode.PASSWORD_ERROR, "用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 1) {
            throw BusinessException.of(ResultCode.USER_DISABLED, "账号已被禁用");
        }

        String role = role(user);
        String token = jwtUtil.generate(user.getId(), user.getUsername(), role, versions.current(user.getId()));

        Map<String, Object> result = new HashMap<>(4);
        result.put("token", token);
        result.put("user", toVO(user, role));
        return result;
    }

    public UserVO getById(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw BusinessException.of(ResultCode.USER_NOT_FOUND, "用户不存在");
        }
        String role = role(user);
        return toVO(user, role);
    }

    private UserVO toVO(User user, String role) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setPhone(user.getPhone());
        vo.setAvatar(user.getAvatar());
        vo.setRole(role);
        return vo;
    }
}
