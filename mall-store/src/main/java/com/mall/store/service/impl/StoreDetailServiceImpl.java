package com.mall.store.service.impl;


import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mall.store.mapper.StoreDetailMapper;
import com.mall.store.pojo.dto.StoreUpdateDTO;
import com.mall.store.pojo.entity.StoreDetail;
import com.mall.store.pojo.vo.StoreDetailVO;
import com.mall.store.service.StoreDetailService;
import org.springframework.stereotype.Service;

@Service
public class StoreDetailServiceImpl extends ServiceImpl<StoreDetailMapper, StoreDetail> implements StoreDetailService {

    @Override
    public void updateStoreInfo(Long storeId, StoreUpdateDTO dto) {
        if (storeId == null) {
            throw new IllegalArgumentException("店铺ID不能为空");
        }
        StoreDetail bean = BeanUtil.toBean(dto, StoreDetail.class);
        bean.setStoreId(storeId);
        // 兼容首次编辑：详情不存在时改为插入，避免 updateById 失效
        StoreDetail exists = getById(storeId);
        if (exists == null) {
            save(bean);
            return;
        }
        updateById(bean);
    }

    @Override
    public StoreDetailVO getStoreDetail(Long storeId) {
        if (storeId == null) {
            throw new IllegalArgumentException("店铺ID不能为空");
        }
        StoreDetail detail = getById(storeId);
        if (detail == null) {
            detail = new StoreDetail();
            detail.setStoreId(storeId);
            save(detail);
        }
        return BeanUtil.toBean(detail, StoreDetailVO.class);
    }
}
