package com.mall.store.controller;

import com.mall.common.result.Result;
import com.mall.common.utils.UserContext;
import com.mall.api.domain.entity.Staff;
import com.mall.store.pojo.dto.StoreUpdateDTO;
import com.mall.store.pojo.vo.StoreDetailVO;
import com.mall.store.service.StoreDetailService;
import com.mall.store.service.StaffService;
import com.mall.store.service.StoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * @author 李青龙
 * @date 2025/04/12 15:54
 * 功能描述:
 */
@RestController
@RequestMapping("/store/api/admin")
@Tag(name = "商家管理接口")
public class StoreAdminController {

    @Autowired
    private StoreDetailService service;

    @Autowired
    private StaffService staffService;

    @GetMapping("/info")
    @Operation(summary = "获取当前商家详细信息")
    public Result<StoreDetailVO> getStoreDetail() {
        Staff staff = staffService.getByUserId();
        if (staff == null) {
            return Result.error("当前用户不是商家员工");
        }
        Long storeId = staff.getStoreId();
        return Result.success(service.getStoreDetail(storeId));
    }

    @PutMapping("/edit")
    @Operation(summary = "更新商家信息")
    public Result<Void> updateStoreInfo(@RequestBody StoreUpdateDTO dto) {
        Staff staff = staffService.getByUserId();
        if (staff == null) {
            return Result.error("当前用户不是商家员工");
        }
        Long storeId = staff.getStoreId();
        service.updateStoreInfo(storeId, dto);
        return Result.success();
    }
}