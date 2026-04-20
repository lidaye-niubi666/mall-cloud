package com.mall.store.controller;

import com.mall.common.result.Result;
import com.mall.api.domain.entity.Staff;
import com.mall.store.pojo.dto.StoreUpdateDTO;
import com.mall.store.pojo.entity.Store;
import com.mall.store.service.StoreService;
import com.mall.store.service.StaffService;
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
    private StoreService storeService;

    @Autowired
    private StaffService staffService;

    @GetMapping("/info")
    @Operation(summary = "获取当前商家详细信息")
    public Result<Store> getStoreDetail() {
        Staff staff = staffService.getByUserId();
        if (staff == null) {
            return Result.error("当前用户不是商家员工");
        }
        Long storeId = staff.getStoreId();
        Store store = storeService.getById(storeId);
        return Result.success(store);
    }

    @PutMapping("/edit")
    @Operation(summary = "更新商家信息")
    public Result<Void> updateStoreInfo(@RequestBody StoreUpdateDTO dto) {
        Staff staff = staffService.getByUserId();
        if (staff == null) {
            return Result.error("当前用户不是商家员工");
        }
        Long storeId = staff.getStoreId();
        Store store = new Store();
        store.setId(storeId);
        if (dto.getName() != null) store.setName(dto.getName());
        if (dto.getLogo() != null) store.setLogo(dto.getLogo());
        if (dto.getDescription() != null) store.setDescription(dto.getDescription());
        if (dto.getContactPhone() != null) store.setContactPhone(dto.getContactPhone());
        if (dto.getAddress() != null) store.setAddress(dto.getAddress());
        if (dto.getBusinessLicense() != null) store.setBusinessLicense(dto.getBusinessLicense());
        
        storeService.updateById(store);
        return Result.success();
    }

}
