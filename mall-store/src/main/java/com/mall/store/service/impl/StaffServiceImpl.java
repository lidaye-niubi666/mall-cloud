package com.mall.store.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mall.common.utils.UserContext;
import com.mall.store.mapper.StaffMapper;
import com.mall.api.domain.entity.Staff;
import com.mall.store.pojo.dto.StaffAddDTO;
import com.mall.store.service.StaffService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class StaffServiceImpl extends ServiceImpl<StaffMapper, Staff> implements StaffService {

    @Autowired
    StaffMapper staffMapper;

    @Override
    public Staff getByUserId() {
        Long userId = UserContext.getUser();
        if (userId == null) {
            return null;
        }
        // 历史脏数据可能出现同一个 user_id 多条记录，这里取在职且最新一条兜底
        LambdaQueryWrapper<Staff> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Staff::getUserId, userId)
                .eq(Staff::getStatus, 1)
                .orderByDesc(Staff::getId)
                .last("limit 1");
        return getOne(queryWrapper, false);
    }

    @Override
    public Staff getByUserId(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<Staff> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Staff::getUserId, id)
                .eq(Staff::getStatus, 1)
                .orderByDesc(Staff::getId)
                .last("limit 1");
        return getOne(queryWrapper, false);
    }

    @Override
    public void addStaff(Long storeId, StaffAddDTO dto) {
        Staff staff = BeanUtil.toBean(dto, Staff.class);
        staff.setStoreId(storeId);
        staffMapper.insert(staff);
    }


}
