package com.mall.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.mall.api.client.StoreClient;
import com.mall.api.domain.entity.Staff;
import com.mall.common.result.Result;
import com.mall.user.config.JwtProperties;
import com.mall.user.mapper.UserMapper;
import com.mall.api.domain.entity.User;
import com.mall.user.service.LoginService;
import com.mall.user.utils.JwtTool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
public class LoginServiceImpl implements LoginService {
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtTool jwtTool;
    @Autowired
    private JwtProperties jwtProperties;
    @Autowired
    private StoreClient storeClient;

    @Override
    public Map<String, String> login(String username, String password, String s, String Yzm) {
        // 1.根据用户名在数据库中查询用户
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);

        User user = userMapper.selectOne(queryWrapper);

        Map<String, String> map = new HashMap<>();

        if (user == null) {
            map.put("error_message", "用户名或密码错误");
            return map;
        }

        if (s == null || Yzm == null) {
            map.put("error_message", "验证码已过期，请刷新后重试");
            return map;
        }

        // 2.检验验证码
        if (!s.equalsIgnoreCase(Yzm)) {
            map.put("error_message", "验证码输入错误");
            return map;
        }


        // 4.校验是否禁用
        if (user.getStatus() == 0) {
            map.put("error_message", "用户被冻结");
            return map;
        }

        // 5.校验密码
        log.info("encodedPassword:"+password);
        log.info("getPassword:"+user.getPassword());
        // 正确的密码比较方式
        if (!passwordEncoder.matches(password, user.getPassword())) {
            map.put("error_message", "用户名或密码错误");
            return map;
        }

        // 6.生成TOKEN
        String token = jwtTool.createToken((long)user.getId(), jwtProperties.getTokenTTL());

        map.put("error_message", "success");
        map.put("jwtToken", token);
        map.put("id", user.getId().toString());
        map.put("username", user.getUsername());
        map.put("phone", user.getPhone());
        map.put("balance", user.getBalance().toString());
        map.put("avatar", user.getAvatar());
        map.put("user_type", user.getUserType() != null ? user.getUserType().getValue() : "customer"); // 用户类型：customer/staff
        map.put("is_platform_admin", user.getPlatformAdmin() != null && user.getPlatformAdmin() ? "1" : "0"); // 是否是平台管理员
        return map;
    }

    @Override
    public Map<String, String> staffLogin(String username, String password, String s, String yzm) {
        Map<String, String> login = login(username, password, s, yzm);
        if(!"success".equals(login.get("error_message"))) {
            return login;
        }
        Long id = Long.parseLong(login.get("id"));
        Result<Staff> staffResult = storeClient.getByUserId(id);
        Staff staff = staffResult.getData();
        if(staff == null) {
            login.remove("jwtToken");
            login.put("error_message", "该管理员不存在");
            return login;
        }
        login.put("storeId", staff.getStoreId().toString());
        return login;
    }

    @Override
    public Map<String, Object> checkAdminPermission(String token) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            // 处理Bearer前缀
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
            }
            
            // 解析token获取用户ID
            Long userId = jwtTool.parseToken(token);
            if (userId == null) {
                result.put("isAdmin", false);
                result.put("message", "token无效");
                return result;
            }
            
            // 查询用户信息
            User user = userMapper.selectById(userId);
            if (user == null) {
                result.put("isAdmin", false);
                result.put("message", "用户不存在");
                return result;
            }
            
            // 检查是否是平台管理员
            boolean isAdmin = user.getPlatformAdmin() != null && user.getPlatformAdmin();
            result.put("isAdmin", isAdmin);
            result.put("userId", userId);
            result.put("username", user.getUsername());
            result.put("userType", user.getUserType() != null ? user.getUserType().getValue() : "customer");
            
        } catch (Exception e) {
            log.error("检查管理员权限失败: {}", e.getMessage(), e);
            result.put("isAdmin", false);
            result.put("message", "检查管理员权限失败: " + e.getMessage());
        }
        
        return result;
    }
}
