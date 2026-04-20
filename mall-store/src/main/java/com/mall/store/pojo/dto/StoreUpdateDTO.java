package com.mall.store.pojo.dto;

import lombok.Data;

@Data
public class StoreUpdateDTO {
    /**
     * 店铺名称
     */
    private String name;
    
    /**
     * 店铺Logo
     */
    private String logo;
    
    /**
     * 店铺描述
     */
    private String description;
    
    /**
     * 联系电话
     */
    private String contactPhone;
    
    /**
     * 店铺地址
     */
    private String address;
    
    /**
     * 营业执照
     */
    private String businessLicense;
}
