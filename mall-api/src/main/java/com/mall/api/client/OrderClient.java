package com.mall.api.client;


import com.mall.common.result.Result;
import com.mall.api.domain.dto.OrderDetailDTO;
import com.mall.api.domain.dto.StoreOrderItemDTO;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(value = "mall-order")
public interface OrderClient {

    @Operation(summary = "支付成功更改订单状态和修改时间")
    @PostMapping("/orders/api/payUpdate/{id}")
    Result<String> payUpdate(@PathVariable Long id);

    @Operation(summary = "根据订单ID获取订单商品明细(支付用)")
    @GetMapping("/orders/api/detail/{orderId}")
    Result<List<OrderDetailDTO>> getOrderDetailForPay(@PathVariable("orderId") Long orderId);

    @GetMapping("/orders/api/getStatus/{id}")
    Result<Integer> getStatus(@PathVariable("id") Long id);

    @GetMapping("/orders/api/store/list")
    Result<List<StoreOrderItemDTO>> listByStore(@RequestParam("storeId") Long storeId,
                                                @RequestParam(value = "status", required = false) Integer status);

    @PostMapping("/orders/api/store/consign/{orderId}")
    Result<String> consignByStore(@PathVariable("orderId") Long orderId,
                                  @RequestParam("storeId") Long storeId);

    @GetMapping("/orders/api/userIdAndProductIds/{orderId}")
    Result<java.util.Map<String, Object>> getUserIdAndProductIds(@PathVariable("orderId") Long orderId);

}
