package com.mall.store.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("store")
public class Store {
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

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

    /**
     * 商家状态，1启用，0关闭
     */
    private Boolean status;
    
    /**
     * 是否平台级商家
     */
    private Boolean isPlatform;

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
    
    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
