package com.mall.user.controller;

import com.mall.common.result.Result;
import com.mall.api.domain.entity.User;
import com.mall.common.utils.UserContext;
import com.mall.user.domain.vo.CommentVO;
import com.mall.user.filter.SensitiveFilterResult;
import com.mall.user.filter.SensitiveWordFilter;
import com.mall.user.service.UserService;
import com.mall.user.utils.JwtTool;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.util.StringUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping("/users/api")
@RequiredArgsConstructor
@Tag(name = "用户管理", description = "用户相关接口") // 替换原来的 @Api 注解
public class UserController {

    private final UserService userService;

    @Autowired
    private SensitiveWordFilter sensitiveWordFilter;

    @Autowired
    private JwtTool jwtTool;

    @Autowired
    private PasswordEncoder passwordEncoder;


    @GetMapping("/findUserById")
    @Operation(summary = "查询用户信息", description = "根据用户ID获取用户详细信息")
    public Result<User> getById() {
        Long id = UserContext.getUser();
        log.info("根据id查询用户信息：{}", id);
        User user = userService.getById(id);
        user.setBalance(user.getBalance()/100);
        return Result.success(user);
    }


    @GetMapping("/findPasswordById")
    @Operation(summary = "查询用户信息", description = "根据用户ID获取用户密码") // 替换 @ApiOperation
    public Result<Integer>findPasswordById(@RequestHeader("Authorization") String token,
                                           String password){
        try {
            // 1. 解析 Token 获取用户 ID
            Long userId = jwtTool.parseToken(token);
            if (userId == null) {
                log.warn("无效的 Token");
                return Result.error("无效的 Token");
            }

            // 2. 根据用户 ID 查询用户信息
            User user = userService.getById(userId);
            if (user == null) {
                log.warn("未找到用户 ID: {}", userId);
                return Result.error("用户不存在");
            }

            // 3. 验证密码是否正确
            boolean isPasswordValid = passwordEncoder.matches(password, user.getPassword());
            if (isPasswordValid) {
                log.info("密码验证成功，用户 ID: {}", userId);
                return Result.success(200); // 返回成功状态码
            } else {
                log.warn("密码验证失败，用户 ID: {}", userId);
                return Result.error("密码错误"); // 返回错误信息
            }
        } catch (Exception e) {
            log.error("根据 ID 查找密码时发生异常: {}", e.getMessage(), e);
            return Result.error("服务器内部错误");
        }
    }


    @PutMapping("/savePwd")
    @Operation(summary = "修改用户信息", description = "修改密码") // 替换 @ApiOperation
    public Result<String>savePwd(String newPassword){
        //根据id修改密码 成功返回200 不成功返回201
        log.info("修改密码");
        String encodedPassword = passwordEncoder.encode(newPassword);
        boolean isUpdate= userService.savePwd(UserContext.getUser(),encodedPassword);
        if(isUpdate) {
            return Result.success("修改成功");
        }else {
            return Result.error("修改失败");
        }
    }

    @GetMapping("/pwdInfo")
    @Operation(summary = "查询用户信息", description = "查密码和账号") // 替换 @ApiOperation
    public Result<Map<String, Object>> pwdInfo(){
        //后端传回username account
        log.info("查询密码和账号");
        return Result.success(userService.pwdInfo());
    }

    @GetMapping("/saveComment")
    @Operation(summary = "保存评论")
    public Result<Integer> saveComment(Long productId,String content,Long parentId){
        SensitiveFilterResult filterResult = sensitiveWordFilter.filterContent(content);

        // 2. 判断是否包含敏感词
//        if (filterResult.containsSensitive()) {
//            log.warn("拦截敏感评论：{} | 敏感词：{}", content, filterResult.getSensitiveWords());
//            return Result.error("评论包含敏感内容：" + filterResult.getSensitiveWords());
//        }

        String safeContent = filterResult.getFilteredContent();

        log.info("保存评论");

        Integer status=userService.saveComment(UserContext.getUser(),productId,safeContent,parentId);
        if(status==1) {
            return Result.success(200);
        }else {
            return Result.error("评论保存失败");
        }
    }

    @GetMapping("/findUserComment")
    @Operation(summary = "查询评论")
    public Result<List<CommentVO>>findComment(){
        log.info("查询评论");
        //后端传回来id user.img user.Nickname commentTime Content replyCount
        List<CommentVO> commentVOSList=userService.findUserComment();
        return Result.success(commentVOSList);
    }

    @GetMapping("/findComment")
    @Operation(summary = "查询评论")
    public Result<List<CommentVO>>findComment(Long productId){
        log.info("查询评论");
        //后端传回来id user.img user.Nickname commentTime Content replyCount
        List<CommentVO> commentVOSList=userService.findComment(productId);
        return Result.success(commentVOSList);
    }

    @GetMapping("/findSecondComment")
    @Operation(summary = "查询二级评论") // 替换 @ApiOperation
    public Result<List<CommentVO> >findSecondComment(Long commentId){
        log.info("查询二级评论");
        List<CommentVO> commentVOSList=userService.findSecondComment(commentId);
        return Result.success(commentVOSList);
    }

    @PostMapping("/updateUser")
    @Operation(summary = "用户修改个人信息")
    public Result<String> updateUser(@RequestBody User user){
        return Result.success(userService.updateById(user) ?"修改成功":"修改失败");
    }

    @GetMapping("/{id}")
    User getById(@PathVariable("id") Long id){
        return userService.getById(id);
    }

    @GetMapping("/search")
    @Operation(summary = "按账号/手机号搜索用户")
    public Result<List<User>> searchUsers(@RequestParam("keyword") String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return Result.success(List.of());
        }
        String kw = keyword.trim();
        List<User> list = userService.lambdaQuery()
                .and(w -> w.like(User::getUsername, kw).or().like(User::getPhone, kw))
                .last("limit 20")
                .list();
        return Result.success(list);
    }

    @GetMapping("/getCommentCount/{id}")
    public Result<Long> getCommentCount(@PathVariable("id") Long productId){
        return Result.success(userService.getCommentCount(productId));
    }

    @RequestMapping("/dev/resetPwdByUsername")
    @Operation(summary = "开发调试：按用户名重置密码")
    public Result<String> resetPwdByUsername(@RequestParam("username") String username,
                                             @RequestParam("newPassword") String newPassword) {
        if (username == null || username.isBlank() || newPassword == null || newPassword.isBlank()) {
            return Result.error("参数不能为空");
        }
        QueryWrapper<User> qw = new QueryWrapper<>();
        qw.eq("username", username);
        User user = userService.getOne(qw);
        if (user == null) {
            return Result.error("用户不存在");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        boolean ok = userService.updateById(user);
        return ok ? Result.success("重置成功") : Result.error("重置失败");
    }

}




