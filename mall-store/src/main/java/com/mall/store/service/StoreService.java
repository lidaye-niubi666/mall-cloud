package com.mall.store.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.mall.api.domain.entity.Staff;
import com.mall.api.domain.entity.SimpleStore;
import com.mall.common.result.Result;
import com.mall.store.pojo.dto.StoreUpdateDTO;
import com.mall.store.pojo.entity.Store;

public interface StoreService extends IService<Store> {
    SimpleStore getStoreNameById(Long id);

    Staff checkStoreStaff();
    
    Result getStoreInfo();
    
    Result<String> editStoreInfo(StoreUpdateDTO updateDTO);

}
