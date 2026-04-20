package com.mall.store.controller;

import com.mall.api.client.UserClient;
import com.mall.api.domain.entity.User;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.mall.common.result.Result;
import com.mall.api.domain.entity.Staff;
import com.mall.store.pojo.dto.StaffAddDTO;
import com.mall.store.pojo.vo.StaffUserCandidateVO;
import com.mall.store.service.StaffService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * @author 李青龙
 * @date 2025/04/12 15:56
 * 功能描述:
 */
@RestController
@RequestMapping("/staff/api/admin")
@Tag(name = "员工管理接口")
public class StaffAdminController {

    @Autowired
    private StaffService staffService;
    @Autowired
    private UserClient userClient;

    private boolean isManager(Staff me) {
        return me != null && me.getPosition() != null && me.getPosition().contains("店长");
    }

    @PostMapping("addStaff")
    @Operation(summary = "添加员工")
    public Result<Void> addStaff(@RequestBody StaffAddDTO dto) {
        Staff me = staffService.getByUserId();
        if (me == null) {
            return Result.error("当前用户不是商家员工");
        }
        if (!isManager(me)) {
            return Result.error("仅店长可操作员工管理");
        }
        if (dto == null || dto.getUserId() == null) {
            return Result.error("请选择要添加的用户");
        }
        if (!StringUtils.hasText(dto.getPosition())) {
            return Result.error("请填写员工职位");
        }
        // 先校验用户是否存在，避免直接写入脏数据
        User user = userClient.getById(dto.getUserId());
        if (user == null || user.getId() == null) {
            return Result.error("该用户不存在");
        }
        // 一个用户只能绑定一条员工关系
        LambdaQueryWrapper<Staff> existsQw = new LambdaQueryWrapper<>();
        existsQw.eq(Staff::getUserId, dto.getUserId()).last("limit 1");
        Staff exists = staffService.getOne(existsQw, false);
        if (exists != null) {
            return Result.error("该用户已是店铺员工，请勿重复添加");
        }
        if (dto.getStatus() == null) {
            dto.setStatus(1L);
        }
        Long storeId = me.getStoreId();
        staffService.addStaff(storeId, dto);
        return Result.success();
    }

    @GetMapping("/searchUser")
    @Operation(summary = "按账号/手机号搜索可添加员工")
    public Result<List<StaffUserCandidateVO>> searchUser(@RequestParam("keyword") String keyword) {
        Staff me = staffService.getByUserId();
        if (me == null) {
            return Result.error("当前用户不是商家员工");
        }
        if (!isManager(me)) {
            return Result.error("仅店长可操作员工管理");
        }
        if (!StringUtils.hasText(keyword)) {
            return Result.success(List.of());
        }
        Result<List<User>> userRes = userClient.searchUsers(keyword.trim());
        List<User> users = userRes == null ? null : userRes.getData();
        if (users == null || users.isEmpty()) {
            return Result.success(List.of());
        }
        List<StaffUserCandidateVO> result = new ArrayList<>(users.size());
        for (User user : users) {
            if (user == null || user.getId() == null) {
                continue;
            }
            LambdaQueryWrapper<Staff> bindQw = new LambdaQueryWrapper<>();
            bindQw.eq(Staff::getUserId, Long.valueOf(user.getId())).last("limit 1");
            Staff bind = staffService.getOne(bindQw, false);
            StaffUserCandidateVO vo = new StaffUserCandidateVO();
            vo.setUserId(Long.valueOf(user.getId()));
            vo.setUsername(user.getUsername());
            vo.setPhone(user.getPhone());
            vo.setAlreadyStaff(bind != null);
            if (bind != null) {
                vo.setBindStoreId(bind.getStoreId());
                vo.setBindPosition(bind.getPosition());
            }
            result.add(vo);
        }
        return Result.success(result);
    }

    @GetMapping("/list")
    @Operation(summary = "查询当前商家员工列表")
    public Result<List<Staff>> list() {
        Staff me = staffService.getByUserId();
        if (me == null) {
            return Result.error("当前用户不是商家员工");
        }
        if (!isManager(me)) {
            return Result.error("仅店长可查看员工列表");
        }
        List<Staff> list = staffService.lambdaQuery()
                .eq(Staff::getStoreId, me.getStoreId())
                .list();
        return Result.success(list);
    }

    @PutMapping("/update")
    @Operation(summary = "更新员工信息(职位/状态)")
    public Result<Void> update(@RequestBody Staff staff) {
        if (staff == null || staff.getId() == null) {
            return Result.error("缺少员工ID");
        }
        Staff me = staffService.getByUserId();
        if (me == null) {
            return Result.error("当前用户不是商家员工");
        }
        if (!isManager(me)) {
            return Result.error("仅店长可操作员工管理");
        }
        // 只能修改自己商家的员工
        Staff db = staffService.getById(staff.getId());
        if (db == null || !db.getStoreId().equals(me.getStoreId())) {
            return Result.error("无权限操作该员工");
        }
        // 只允许更新 position/status
        Staff toUpdate = new Staff();
        toUpdate.setId(staff.getId());
        toUpdate.setPosition(staff.getPosition());
        toUpdate.setStatus(staff.getStatus());
        toUpdate.setUpdatedAt(LocalDateTime.now());
        staffService.updateById(toUpdate);
        return Result.success();
    }

    @DeleteMapping("/delete/{id}")
    @Operation(summary = "删除员工")
    public Result<Void> delete(@PathVariable("id") Long id) {
        Staff me = staffService.getByUserId();
        if (me == null) {
            return Result.error("当前用户不是商家员工");
        }
        if (!isManager(me)) {
            return Result.error("仅店长可操作员工管理");
        }
        Staff db = staffService.getById(id);
        if (db == null || !db.getStoreId().equals(me.getStoreId())) {
            return Result.error("无权限操作该员工");
        }
        staffService.removeById(id);
        return Result.success();
    }

}