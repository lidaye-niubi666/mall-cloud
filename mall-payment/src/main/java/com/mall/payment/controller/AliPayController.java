package com.mall.payment.controller;

/**
 * @author 李青龙
 * @date 2025/04/12 19:48
 * 功能描述:
 */

import com.alipay.easysdk.factory.Factory;
import com.mall.api.client.CartClient;
import com.mall.api.client.OrderClient;
import com.mall.api.client.ProductClient;
import com.mall.api.domain.dto.OrderDetailDTO;
import com.mall.api.domain.entity.OrderDetailProduct;
import com.mall.common.result.Result;
import com.mall.payment.config.AliPayConfig;
import com.mall.payment.pojo.dto.PaymentDTO;
import com.mall.payment.pojo.entity.AliPay;
import com.mall.payment.pojo.vo.PaymentVO;
import com.mall.payment.service.PaymentService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.request.AlipayTradePagePayRequest;
import com.alipay.api.request.AlipayTradeQueryRequest;
import com.alipay.api.response.AlipayTradeQueryResponse;

import java.text.SimpleDateFormat;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/alipay")
@Transactional(rollbackFor = Exception.class)
public class AliPayController {

    @Autowired
    ProductClient productClient;

    @Autowired
    OrderClient orderClient;

    @Autowired
    CartClient cartClient;

    @Resource
    AliPayConfig aliPayConfig;

    @Autowired
    private PaymentService paymentService;

    private static final String GATEWAY_URL = "https://openapi-sandbox.dl.alipaydev.com/gateway.do";
    private static final String FORMAT = "JSON";
    private static final String CHARSET = "utf-8";
    private static final String SIGN_TYPE = "RSA2";
    private static final int SUBJECT_MAX_LEN = 120;

    @RequestMapping("/pay") // &subject=xxx&traceNo=xxx&totalAmount=xxx
    public Result<Object> pay(AliPay aliPay, HttpServletResponse httpResponse, @RequestHeader(value = "user-info",required = false) String userInfo) throws Exception {
        if (aliPay == null || aliPay.getTradeNo() == null) {
            return Result.error("缺少订单号tradeNo");
        }
        Long orderId;
        try {
            orderId = Long.valueOf(aliPay.getTradeNo());
        } catch (NumberFormatException e) {
            return Result.error("订单号tradeNo不合法");
        }
        // 幂等保护：已支付及后续状态不允许重复拉起支付
        Result<Integer> statusRes = orderClient.getStatus(orderId);
        if (statusRes != null && statusRes.getCode() == 1 && statusRes.getData() != null) {
            Integer status = statusRes.getData();
            if (status >= 2) {
                return Result.error("订单已支付或已完结，请勿重复支付");
            }
        }

        // 1) 根据订单号获取订单明细，支持多商品支付
        Result<java.util.List<OrderDetailDTO>> detailRes = orderClient.getOrderDetailForPay(orderId);
        if (detailRes == null || detailRes.getCode() != 1 || detailRes.getData() == null || detailRes.getData().isEmpty()) {
            return Result.error("订单明细获取失败");
        }
        java.util.List<OrderDetailDTO> details = detailRes.getData();

        // 2) 校验库存
        for (OrderDetailDTO d : details) {
            Result<OrderDetailProduct> pRes = productClient.getById(d.getProductId());
            if (pRes == null || pRes.getCode() != 1 || pRes.getData() == null) {
                return Result.error("商品信息获取失败");
            }
            OrderDetailProduct p = pRes.getData();
            if (p.getStock() == null || p.getStock() < d.getNum()) {
                return Result.error("商品库存不足: " + d.getName());
            }
        }

        // 3) 计算订单总金额与展示标题
        BigDecimal total = BigDecimal.ZERO;
        for (OrderDetailDTO d : details) {
            if (d.getPriceYuan() != null && d.getNum() != null) {
                total = total.add(d.getPriceYuan().multiply(BigDecimal.valueOf(d.getNum())));
            }
        }
        String subject;
        if (details.size() == 1) {
            subject = details.get(0).getName();
        } else {
            subject = details.get(0).getName() + " 等" + details.size() + "件商品";
        }
        subject = normalizeSubject(subject);
        if (total == null || total.compareTo(BigDecimal.ZERO) <= 0) {
            return Result.error("订单金额必须大于0");
        }

        // 重置数据库后订单ID会复用，避免 out_trade_no 冲突（支付宝要求商户订单号唯一）
        String outTradeNo = orderId + "_" + System.currentTimeMillis();

        AlipayClient alipayClient = new DefaultAlipayClient(GATEWAY_URL, aliPayConfig.getAppId(),
                aliPayConfig.getAppPrivateKey(), FORMAT, CHARSET, aliPayConfig.getAlipayPublicKey(), SIGN_TYPE);

        AlipayTradePagePayRequest request = new AlipayTradePagePayRequest();

        request.setNotifyUrl(aliPayConfig.getNotifyUrl());
        if (aliPayConfig.getReturnUrl() != null && !aliPayConfig.getReturnUrl().isBlank()) {
            String base = aliPayConfig.getReturnUrl();
            String sep = base.contains("?") ? "&" : "?";
            // tradeNo: 订单ID；outTradeNo: 商户订单号（唯一）
            request.setReturnUrl(base + sep + "tradeNo=" + orderId + "&outTradeNo=" + outTradeNo);
        }
        request.setBizContent("{\"out_trade_no\":\"" + outTradeNo + "\","
                + "\"total_amount\":\"" + total.toPlainString() + "\","
                + "\"subject\":\"" + subject + "\","
                + "\"product_code\":\"FAST_INSTANT_TRADE_PAY\"}");

        String form = "";
        try {
            // 调用SDK生成表单
            form = alipayClient.pageExecute(request).getBody();
        } catch (AlipayApiException e) {
            e.printStackTrace();
        }
        httpResponse.setContentType("text/html;charset=" + CHARSET);
        // 直接将完整的表单html输出到页面
        httpResponse.getWriter().write(form);
        httpResponse.getWriter().flush();
        httpResponse.getWriter().close();

        return null;
    }

    @RequestMapping("/sync")
    public Result<String> syncPay(@RequestParam("outTradeNo") String outTradeNo) {
        Long orderId = extractOrderId(outTradeNo);
        if (orderId == null) {
            return Result.error("非法商户订单号");
        }
        try {
            AlipayClient alipayClient = new DefaultAlipayClient(GATEWAY_URL, aliPayConfig.getAppId(),
                    aliPayConfig.getAppPrivateKey(), FORMAT, CHARSET, aliPayConfig.getAlipayPublicKey(), SIGN_TYPE);
            AlipayTradeQueryRequest req = new AlipayTradeQueryRequest();
            req.setBizContent("{\"out_trade_no\":\"" + outTradeNo + "\"}");
            AlipayTradeQueryResponse resp = alipayClient.execute(req);
            if (resp == null) {
                return Result.error("查询支付结果失败");
            }
            // 沙箱返回：TRADE_SUCCESS / WAIT_BUYER_PAY / TRADE_CLOSED 等
            if (!resp.isSuccess()) {
                return Result.error(resp.getSubMsg() != null ? resp.getSubMsg() : "查询支付结果失败");
            }
            String tradeStatus = resp.getTradeStatus();
            if (!"TRADE_SUCCESS".equals(tradeStatus)) {
                return Result.error("当前支付状态：" + tradeStatus);
            }

            // 幂等：已支付不重复处理
            Result<Integer> statusRes = orderClient.getStatus(orderId);
            if (statusRes != null && statusRes.getCode() == 1 && statusRes.getData() != null && statusRes.getData() >= 2) {
                return Result.success("订单已处理");
            }

            // 更新订单状态为已支付
            orderClient.payUpdate(orderId);
            // 扣库存
            Result<java.util.List<OrderDetailDTO>> detailRes = orderClient.getOrderDetailForPay(orderId);
            if (detailRes != null && detailRes.getCode() == 1 && detailRes.getData() != null) {
                for (OrderDetailDTO d : detailRes.getData()) {
                    productClient.decrementStock(d.getProductId(), d.getNum());
                }
            }
            return Result.success("支付成功已同步");
        } catch (Exception e) {
            log.error("同步支付异常 outTradeNo={}", outTradeNo, e);
            return Result.error("同步支付异常");
        }
    }


//    @PostMapping("/notify")  // 注意这里必须是POST接口
//    public String payNotify(HttpServletRequest request) throws Exception {
//
//        if (request.getParameter("trade_status").equals("TRADE_SUCCESS")) {
//            System.out.println("=========支付宝异步回调========");
//
//            Map<String, String> params = new HashMap<>();
//            Map<String, String[]> requestParams = request.getParameterMap();
//
//            for (String name : requestParams.keySet()) {
//                params.put(name, request.getParameter(name));
//                // System.out.println(name + " = " + request.getParameter(name));
//            }
//
//
//            //商户订单号
//            String tradeNo = params.get("out_trade_no");
//            //买家付款时间
//            String gmtPayment = params.get("gmt_payment");
//            //支付宝交易凭证号
//            String alipayTradeNo = params.get("trade_no");
//
//
//            // 支付宝验签
//            if (Factory.Payment.Common().verifyNotify(params)) {
//                // 验签通过
//                System.out.println("交易名称: " + params.get("subject"));
//                System.out.println("交易状态: " + params.get("trade_status"));
//                System.out.println("支付宝交易凭证号: " + params.get("trade_no"));
//                System.out.println("商户订单号: " + params.get("out_trade_no"));
//                System.out.println("交易金额: " + params.get("total_amount"));
//                System.out.println("买家在支付宝唯一id: " + params.get("buyer_id"));
//                System.out.println("买家付款时间: " + params.get("gmt_payment"));
//                System.out.println("买家付款金额: " + params.get("buyer_pay_amount"));
//
//                // 更新订单未已支付
////                Orders order = new Orders();
////                order.setId(Long.valueOf(tradeNo));
////                order.setStatus(2);
////                shopOrderMapper.updateById(order);
//            }
//        }
//        return "success";
//    }

    @RequestMapping("/notify")
    public String notify(HttpServletRequest request) {
        Map<String, String> params = convertParams(request);
        log.info("支付宝回调参数: {}", params); // 记录完整参数

        try {
            // 1. 验签
//            if (!Factory.Payment.Common().verifyNotify(params)) {
//                log.warn("支付宝验签失败");
//                return "failure";
//            }

            // 2. 处理交易成功逻辑
            if ("TRADE_SUCCESS".equals(params.get("trade_status"))) {
                String tradeNo = params.get("trade_no"); // 支付宝交易号
                String outTradeNo = params.get("out_trade_no"); // 商户订单号
                Long orderId = extractOrderId(outTradeNo);
                if (orderId == null) {
                    log.error("非法商户订单号: {}", outTradeNo);
                    return "failure";
                }

                // 2.1 更新订单状态
                orderClient.payUpdate(orderId);

                // 2.2 扣减商品库存(按订单明细扣减，支持多商品)
                Result<java.util.List<OrderDetailDTO>> detailRes = orderClient.getOrderDetailForPay(orderId);
                if (detailRes != null && detailRes.getCode() == 1 && detailRes.getData() != null) {
                    for (OrderDetailDTO d : detailRes.getData()) {
                        productClient.decrementStock(d.getProductId(), d.getNum());
                    }
                }

                // 2.3 清除购物车中已支付的商品
                try {
                    Result<java.util.Map<String, Object>> userProductRes = orderClient.getUserIdAndProductIds(orderId);
                    if (userProductRes != null && userProductRes.getCode() == 1 && userProductRes.getData() != null) {
                        java.util.Map<String, Object> data = userProductRes.getData();
                        Long userId = data.get("userId") != null ? Long.valueOf(data.get("userId").toString()) : null;
                        
                        // Safely extract productIds
                        Object productIdsObj = data.get("productIds");
                        java.util.List<Long> productIds = null;
                        if (productIdsObj instanceof java.util.List) {
                            try {
                                productIds = (java.util.List<Long>) productIdsObj;
                            } catch (ClassCastException e) {
                                // Try to convert if it's a list of integers or strings
                                java.util.List<?> rawList = (java.util.List<?>) productIdsObj;
                                productIds = new java.util.ArrayList<>();
                                for (Object item : rawList) {
                                    if (item instanceof Number) {
                                        productIds.add(((Number) item).longValue());
                                    } else if (item instanceof String) {
                                        try {
                                            productIds.add(Long.parseLong((String) item));
                                        } catch (NumberFormatException ex) {
                                            log.warn("无法解析商品ID: {}", item);
                                        }
                                    }
                                }
                            }
                        }
                        
                        if (userId != null && productIds != null && !productIds.isEmpty()) {
                            cartClient.deleteByUserIdAndProductIds(userId, productIds);
                        }
                    }
                } catch (Exception e) {
                    log.error("清除购物车失败: {}", e.getMessage(), e);
                }

                // 2.4 记录支付信息
                PaymentDTO paymentDTO = new PaymentDTO();

                paymentDTO.setBizOrderNo(orderId);
                paymentDTO.setAmount((int) (Double.parseDouble(params.get("total_amount")) * 100));

                // 定义时间格式
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

                // 获取时间字符串
                String gmtPayment = params.get("gmt_payment");

                // 解析为 LocalDateTime
                LocalDateTime localDateTime = LocalDateTime.parse(gmtPayment, formatter);

                // 将 LocalDateTime 转换为 Date
                Date payTime = Date.from(localDateTime.atZone(ZoneId.systemDefault()).toInstant());

                paymentDTO.setPaySuccessTime(payTime);
                paymentDTO.setBizUserId(Long.valueOf(params.get("buyer_id"))); // 支付宝返回的买家ID);
                paymentService.pay(paymentDTO);

                log.info("支付成功处理完成 - 订单: {}, 商户单号: {}", orderId, outTradeNo);
            }
            return "success";
        } catch (Exception e) {
            log.error("支付宝回调处理异常", e);
            return "failure";
        }
    }

    private Map<String, String> convertParams(HttpServletRequest request) {
        Map<String, String[]> requestParams = request.getParameterMap();
        Map<String, String> params = new HashMap<>();

        for (String name : requestParams.keySet()) {
            params.put(name, request.getParameter(name));
        }
        return params;
    }

    private Long extractOrderId(String outTradeNo) {
        if (outTradeNo == null || outTradeNo.isBlank()) {
            return null;
        }
        String[] parts = outTradeNo.split("_");
        if (parts.length == 0 || parts[0].isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(parts[0]);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String normalizeSubject(String raw) {
        String s = (raw == null || raw.isBlank()) ? "商城订单支付" : raw.trim();
        // 去掉可能导致网关/签名问题的双引号
        s = s.replace("\"", "");
        if (s.length() > SUBJECT_MAX_LEN) {
            s = s.substring(0, SUBJECT_MAX_LEN);
        }
        return s;
    }
}
