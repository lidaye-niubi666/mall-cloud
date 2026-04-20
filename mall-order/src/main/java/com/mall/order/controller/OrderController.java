package com.mall.order.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.mall.api.client.ProductClient;
import com.mall.api.domain.dto.ProductDTO;
import com.mall.common.result.Result;
import com.mall.api.domain.dto.OrderDetailDTO;
import com.mall.api.domain.dto.StoreOrderItemDTO;
import com.mall.order.pojo.OrderDetail;
import com.mall.order.pojo.Orders;
import com.mall.order.pojo.dto.OrdersDTO;
import com.mall.order.pojo.vo.OrderDetailVO;
import com.mall.order.pojo.vo.OrdersVO;
import com.mall.order.mapper.OrderDetailMapper;
import com.mall.order.mapper.OrdersMapper;
import com.mall.order.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Tag(name = "订单服务接口")
@RestController
@RequestMapping(path = "/orders/api")
public class OrderController {
    @Autowired
    private OrdersAddService ordersAddService;


    @Operation(summary = "添加订单")
    @PostMapping("/add")
    public Result<String> addOrders(@RequestBody OrdersDTO ordersDTO) {
        return ordersAddService.addOrders(ordersDTO);
    }

    @Autowired
    private OrderInfoService orderInfoService;

    @Operation(summary = "根据用户Id获取其订单")
    @PostMapping("/infoByUserId")
    public Result<List<OrderDetailVO>> getOrderInfoByUserId() {
        return Result.success(orderInfoService.getOrderInfoByUserId());
    }

    @Autowired
    private OrderDetailInfoService orderDetailInfoService;

    @Operation(summary = "根据订单Id获取订单详情")
    @PostMapping("/infoByOrderId")
    public Result<List<OrderDetailVO>> getOrderDetailInfoByOrderId(@RequestBody(required = false) Map<String, Object> requestBody,
                                                                   @RequestParam(value = "orderId", required = false) Long orderIdParam) {
        Long orderId = null;
        
        // 从RequestBody中获取orderId
        if (requestBody != null && requestBody.containsKey("orderId")) {
            Object orderIdObj = requestBody.get("orderId");
            if (orderIdObj instanceof Number) {
                orderId = ((Number) orderIdObj).longValue();
            } else if (orderIdObj instanceof String) {
                try {
                    orderId = Long.parseLong((String) orderIdObj);
                } catch (NumberFormatException e) {
                    return Result.error("订单ID格式错误");
                }
            }
        }
        
        // 如果RequestBody中没有，尝试从RequestParam中获取
        if (orderId == null) {
            orderId = orderIdParam;
        }
        
        if (orderId == null) {
            return Result.error("缺少订单ID");
        }
        Result<List<OrderDetail>> result = orderDetailInfoService.getOrderDetailInfoByOrderId(orderId);
        List<OrderDetailVO> voList = result.getData().stream()
                .map(OrderDetailVO::fromEntity)
                .collect(Collectors.toList());
        // 获取订单状态和支付类型
        Orders order = ordersMapper.selectById(orderId);
        if (order != null) {
            for (OrderDetailVO vo : voList) {
                vo.setStatus(order.getStatus());
                vo.setPaymentType(order.getPaymentType());
            }
        }
        return Result.success(voList);
    }

    @Operation(summary = "根据订单Id获取订单详情(支付用)")
    @GetMapping("/detail/{orderId}")
    public Result<List<OrderDetailDTO>> getOrderDetailForPay(@PathVariable Long orderId) {
        Result<List<OrderDetail>> result = orderDetailInfoService.getOrderDetailInfoByOrderId(orderId);
        List<OrderDetail> details = result.getData();
        if (details == null || details.isEmpty()) {
            return Result.error("订单明细不存在");
        }
        List<OrderDetailDTO> dtoList = details.stream().map(detail -> {
            OrderDetailDTO dto = new OrderDetailDTO();
            dto.setProductId(detail.getProductId());
            dto.setName(detail.getName());
            dto.setNum(detail.getNum());
            dto.setPriceYuan(detail.getPriceYuan());
            dto.setImage(detail.getImage());
            return dto;
        }).collect(Collectors.toList());
        return Result.success(dtoList);
    }

    @Autowired
    private OrdersPaidService ordersPaidService;

    @Autowired
    private OrdersConsignService ordersConsignService;
    @Autowired
    private OrderDetailMapper orderDetailMapper;
    @Autowired
    private OrdersMapper ordersMapper;
    @Autowired
    private ProductClient productClient;

    @Operation(summary = "发货后更改订单状态和发货时间")
    @PostMapping("/payUpdate/{id}")
    public Result<String> payUpdate(@PathVariable Long id) {
        return ordersPaidService.updateOrdersPaid(id);
    }

    @Operation(summary = "发货后更改订单状态和发货时间")
    @PostMapping("/consignUpdate/{id}")
    public Result<String> consign(@PathVariable Long id) {
        return ordersConsignService.consign(id);
    }

    @GetMapping("/getStatus/{id}")
    public Result<Integer> getStatus(@PathVariable Long id) {
        return Result.success(ordersConsignService.getStatus(id));
    }

    @PostMapping("/pay")
    @Operation(summary = "订单页发起支付前校验")
    public Result<String> pay(@RequestBody Map<String, Object> body) {
        if (body == null || body.get("orderId") == null) {
            return Result.error("缺少订单ID");
        }
        Long orderId;
        try {
            orderId = Long.valueOf(String.valueOf(body.get("orderId")));
        } catch (Exception e) {
            return Result.error("订单ID不合法");
        }
        Orders order = ordersMapper.selectById(orderId);
        if (order == null) {
            return Result.error("订单不存在");
        }
        if (order.getStatus() != null && order.getStatus() >= 2) {
            return Result.error("订单已支付或已完结");
        }
        return Result.success(String.valueOf(orderId));
    }

    @PostMapping("/confirmReceive")
    @Operation(summary = "用户确认收货")
    public Result<String> confirmReceive(@RequestBody Map<String, Object> body) {
        if (body == null || body.get("orderId") == null) {
            return Result.error("缺少订单ID");
        }
        Long orderId;
        try {
            orderId = Long.valueOf(String.valueOf(body.get("orderId")));
        } catch (Exception e) {
            return Result.error("订单ID不合法");
        }
        Orders order = ordersMapper.selectById(orderId);
        if (order == null) {
            return Result.error("订单不存在");
        }
        if (order.getStatus() == null || order.getStatus() != 3) {
            return Result.error("当前订单状态不可确认收货");
        }
        Date now = new Date();
        order.setStatus(4);
        order.setEndTime(now);
        order.setUpdateTime(now);
        ordersMapper.updateById(order);
        return Result.success("确认收货成功");
    }

    @GetMapping("/store/list")
    @Operation(summary = "商家端：按店铺查询订单明细")
    public Result<List<StoreOrderItemDTO>> listByStore(@RequestParam("storeId") Long storeId,
                                                        @RequestParam(value = "status", required = false) Integer status) {
        if (storeId == null) {
            return Result.error("缺少店铺ID");
        }
        List<OrderDetail> details = orderDetailMapper.selectList(new QueryWrapper<>());
        if (details == null || details.isEmpty()) {
            return Result.success(List.of());
        }
        Map<Long, ProductDTO> productCache = new HashMap<>();
        List<StoreOrderItemDTO> items = new ArrayList<>();
        for (OrderDetail d : details) {
            if (d == null || d.getProductId() == null) {
                continue;
            }
            ProductDTO p = productCache.get(d.getProductId());
            if (p == null) {
                Result<ProductDTO> pRes = productClient.getProductById(String.valueOf(d.getProductId()));
                p = (pRes != null && pRes.getCode() == 1) ? pRes.getData() : null;
                if (p != null) {
                    productCache.put(d.getProductId(), p);
                }
            }
            if (p == null || p.getStoreId() == null || !storeId.equals(p.getStoreId())) {
                continue;
            }
            Orders order = ordersMapper.selectById(d.getOrderId());
            if (order == null) {
                continue;
            }
            if (status != null && !status.equals(order.getStatus())) {
                continue;
            }
            StoreOrderItemDTO dto = new StoreOrderItemDTO();
            dto.setOrderId(d.getOrderId());
            dto.setProductId(d.getProductId());
            dto.setName(d.getName());
            dto.setImage(d.getImage());
            dto.setNum(d.getNum());
            BigDecimal priceYuan = d.getPriceYuan();
            dto.setPriceYuan(priceYuan);
            if (priceYuan != null && d.getNum() != null) {
                dto.setTotalFeeYuan(priceYuan.multiply(BigDecimal.valueOf(d.getNum())));
            } else {
                dto.setTotalFeeYuan(null);
            }
            dto.setPaymentType(order.getPaymentType());
            dto.setStatus(order.getStatus());
            dto.setCreateTime(order.getCreateTime());
            items.add(dto);
        }
        // 按照创建时间倒序排序
        items.sort((a, b) -> {
            if (a.getCreateTime() == null && b.getCreateTime() == null) return 0;
            if (a.getCreateTime() == null) return 1;
            if (b.getCreateTime() == null) return -1;
            return b.getCreateTime().compareTo(a.getCreateTime());
        });
        return Result.success(items);
    }

    @PostMapping("/store/consign/{orderId}")
    @Operation(summary = "商家端：订单发货")
    public Result<String> consignByStore(@PathVariable("orderId") Long orderId,
                                         @RequestParam("storeId") Long storeId) {
        if (storeId == null) {
            return Result.error("缺少店铺ID");
        }
        if (orderId == null) {
            return Result.error("缺少订单ID");
        }
        QueryWrapper<OrderDetail> qw = new QueryWrapper<>();
        qw.eq("order_id", orderId);
        List<OrderDetail> details = orderDetailMapper.selectList(qw);
        if (details == null || details.isEmpty()) {
            return Result.error("订单不存在");
        }
        boolean hasStoreProduct = false;
        for (OrderDetail d : details) {
            Result<ProductDTO> pRes = productClient.getProductById(String.valueOf(d.getProductId()));
            ProductDTO p = (pRes != null && pRes.getCode() == 1) ? pRes.getData() : null;
            if (p != null && storeId.equals(p.getStoreId())) {
                hasStoreProduct = true;
                break;
            }
        }
        if (!hasStoreProduct) {
            return Result.error("无权限操作该订单");
        }
        return ordersConsignService.consign(orderId);
    }

    @GetMapping("/userIdAndProductIds/{orderId}")
    @Operation(summary = "获取订单的用户ID和商品ID列表")
    public Result<Map<String, Object>> getUserIdAndProductIds(@PathVariable Long orderId) {
        if (orderId == null) {
            return Result.error("缺少订单ID");
        }
        Orders order = ordersMapper.selectById(orderId);
        if (order == null) {
            return Result.error("订单不存在");
        }
        QueryWrapper<OrderDetail> qw = new QueryWrapper<>();
        qw.eq("order_id", orderId);
        List<OrderDetail> details = orderDetailMapper.selectList(qw);
        List<Long> productIds = details.stream()
                .map(OrderDetail::getProductId)
                .collect(Collectors.toList());
        Map<String, Object> result = new HashMap<>();
        result.put("userId", order.getUserId());
        result.put("productIds", productIds);
        return Result.success(result);
    }
}