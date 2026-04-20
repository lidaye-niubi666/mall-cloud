package com.mall.store.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mall.api.domain.entity.Staff;
import com.mall.api.domain.entity.SimpleStore;
import com.mall.common.result.Result;
import com.mall.common.utils.UserContext;
import com.mall.store.mapper.StoreMapper;
import com.mall.store.pojo.dto.StoreUpdateDTO;
import com.mall.store.pojo.entity.Store;
import com.mall.store.service.StaffService;
import com.mall.store.service.StoreService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class StoreServiceImpl extends ServiceImpl<StoreMapper, Store> implements StoreService {
    @Autowired
    StoreMapper storeMapper;
    @Autowired
    private StaffService staffService;

    @Override
    public SimpleStore getStoreNameById(Long id) {
        QueryWrapper<Store> queryWrapper = new QueryWrapper<>();
        queryWrapper.lambda().eq(Store::getId, id)
                .select(Store::getId, Store::getName);
        Store store = storeMapper.selectOne(queryWrapper);
        if (store == null) {
            return null;
        }
        SimpleStore simpleStore = new SimpleStore();
        simpleStore.setId(store.getId());
        simpleStore.setName(store.getName());

        return simpleStore;
    }

    @Override
    public Staff checkStoreStaff() {
        // 按 staff 表判定商家员工身份，而不是用户类型字段
        Staff staff = staffService.getByUserId();
        if (staff == null) {
            return null;
        }
        if (staff.getStatus() == null || staff.getStatus() != 1) {
            return null;
        }
        return staff;
    }
    
    @Override
    public Result getStoreInfo() {
        // 获取当前登录用户
        Long userId = UserContext.getUser();
        if (userId == null) {
            return Result.error("用户未登录");
        }
        
        // 获取员工信息
        Staff staff = staffService.getByUserId();
        if (staff == null) {
            return Result.error("不是商家员工");
        }
        
        // 获取店铺信息
        Long storeId = staff.getStoreId();
        if (storeId == null) {
            return Result.error("未关联店铺");
        }
        
        Store store = storeMapper.selectById(storeId);
        if (store == null) {
            return Result.error("店铺不存在");
        }
        
        return Result.success(store);
    }
    
    @Override
    public Result<String> editStoreInfo(StoreUpdateDTO updateDTO) {
        // 获取当前登录用户
        Long userId = UserContext.getUser();
        if (userId == null) {
            return Result.error("用户未登录");
        }
        
        // 获取员工信息
        Staff staff = staffService.getByUserId();
        if (staff == null) {
            return Result.error("不是商家员工");
        }
        
        // 获取店铺ID
        Long storeId = staff.getStoreId();
        if (storeId == null) {
            return Result.error("未关联店铺");
        }
        
        // 更新店铺信息
        Store store = new Store();
        store.setId(storeId);
        if (updateDTO.getName() != null) {
            store.setName(updateDTO.getName());
        }
        if (updateDTO.getLogo() != null) {
            store.setLogo(updateDTO.getLogo());
        }
        if (updateDTO.getDescription() != null) {
            store.setDescription(updateDTO.getDescription());
        }
        if (updateDTO.getContactPhone() != null) {
            store.setContactPhone(updateDTO.getContactPhone());
        }
        if (updateDTO.getAddress() != null) {
            store.setAddress(updateDTO.getAddress());
        }
        if (updateDTO.getBusinessLicense() != null) {
            store.setBusinessLicense(updateDTO.getBusinessLicense());
        }
        
        int result = storeMapper.updateById(store);
        if (result > 0) {
            return Result.success("更新成功");
        }
        return Result.error("更新失败");
    }
}
