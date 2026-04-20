package com.mall.product.controller;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mall.common.domain.PageDTO;
import com.mall.common.domain.PageQuery;
import com.mall.common.result.Result;
import com.mall.product.pojo.dto.ProductDTO;
import com.mall.product.pojo.dto.ProductStatusDTO;
import com.mall.product.pojo.dto.QueryProductParams;
import com.mall.product.pojo.entity.Product;
import com.mall.common.constant.ProductStatusConstant;
import com.mall.product.pojo.vo.PageVO;
import com.mall.product.pojo.vo.ProductVO;
import com.mall.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

@RestController
@RequestMapping("/products/api")
@Tag(name = "ProductController", description = "商品服务接口")
@Slf4j
public class ProductController {

    @Autowired
    private ProductService productService;

    @Operation(summary = "条件查询", description = "根据条件分页查询商品列表")
    @PostMapping("/select/query")
    public Result<PageVO<ProductVO>> getProducts(@RequestBody QueryProductParams query) {
        try {
            PageVO<ProductVO> res = productService.getProducts(query);
            return Result.success(res);
        } catch (IOException e) {
            return Result.error("ES查询失败");
        }
    }

    @Operation(summary = "获取搜索建议", description = "根据关键词获取搜索建议")
    @PostMapping("/select/recommends")
    public Result<List<String>> getRecommends(@RequestBody QueryProductParams query) {
        try {
            List<String> res = productService.getRecommends(query);
            return Result.success(res);
        } catch (IOException e) {
            return Result.error("查询建议获取失败");
        }
    }

    @Operation(summary = "获取商品详情", description = "根据ID获取商品详细信息")
    @GetMapping("/select/{id}")
    public Result<ProductDTO> getById(
            @Parameter(description = "商品ID", required = true, example = "1")
            @PathVariable Long id) {
        Product product = productService.getById(id);
        return Result.success(convertToDTO(product));
    }

    @Operation(summary = "获取所有商品", description = "获取全部商品列表")
    @GetMapping("/select")
    public Result<List<ProductDTO>> list() {
        List<Product> products = productService.list();
        List<ProductDTO> dtos = products.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
        return Result.success(dtos);
    }

    @Operation(summary = "新增商品", description = "创建新的商品信息")
    @PostMapping("/add")
    public Result save(
            @Parameter(description = "商品信息", required = true)
            @RequestBody ProductDTO productDTO) {
        log.info("新增商品:{}", productDTO);
        productService.saveProduct(productDTO);
        return Result.success();
    }

    @Operation(summary = "删除商品", description = "根据ID删除商品")
    @DeleteMapping("delete/{id}")
    public Result remove(
            @Parameter(description = "商品ID", required = true, example = "1")
            @PathVariable Long id) {
        log.info("删除商品:{}", id);
        productService.removeProduct(id);
        return Result.success();
    }

    @Operation(summary = "更新商品", description = "更新商品详细信息")
    @PutMapping("update")
    public Result update(
            @Parameter(description = "商品信息", required = true)
            @RequestBody ProductDTO productDTO) {
        log.info("更新商品信息:{}", productDTO);
        productService.updateProduct(productDTO);
        return Result.success();
    }

    @Operation(summary = "分页查询", description = "通用商品分页查询")
    @GetMapping("/select/byCategoryPage/{category}")
    public Result<PageDTO<ProductDTO>> queryProductByPage(
            @Parameter(description = "页码", example = "1") @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @Parameter(description = "每页数量", example = "20") @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @Parameter(description = "是否升序", example = "true") @RequestParam(value = "isAsc", required = false) Boolean isAsc,
            @Parameter(description = "排序字段", example = "createTime") @RequestParam(value = "sortBy", required = false) String sortBy,
            @PathVariable String category) {
        try {
            category = URLDecoder.decode(category, StandardCharsets.UTF_8.name());
        } catch (UnsupportedEncodingException e) {
            log.error("URL解码失败", e);
        }
        // 创建PageQuery对象
        PageQuery query = new PageQuery();
        if (pageNo != null) query.setPageNo(pageNo);
        if (pageSize != null) query.setPageSize(pageSize);
        if (isAsc != null) query.setIsAsc(isAsc);
        if (sortBy != null) query.setSortBy(sortBy);
        
        return Result.success(productService.guessYou(query,category));
    }

    @Operation(summary = "分页查询", description = "通用商品分页查询")
    @GetMapping("/select/page")
    public Result<PageDTO<ProductDTO>> queryProductByPage(
            @Parameter(description = "页码", example = "1") @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @Parameter(description = "每页数量", example = "20") @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @Parameter(description = "是否升序", example = "true") @RequestParam(value = "isAsc", required = false) Boolean isAsc,
            @Parameter(description = "排序字段", example = "createTime") @RequestParam(value = "sortBy", required = false) String sortBy) {
        try {
            // 创建PageQuery对象
            PageQuery query = new PageQuery();
            if (pageNo != null) query.setPageNo(pageNo);
            if (pageSize != null) query.setPageSize(pageSize);
            if (isAsc != null) query.setIsAsc(isAsc);
            if (sortBy != null) query.setSortBy(sortBy);
            
            log.info("查询商品分页，参数: pageNo={}, pageSize={}, isAsc={}, sortBy={}", 
                    pageNo, pageSize, isAsc, sortBy);
            Page<Product> result = productService.page(query.toMpPage("update_time", false));
            PageDTO<ProductDTO> pageDTO = PageDTO.of(result, ProductDTO.class);
            log.info("查询成功，返回 {} 条记录", pageDTO.getList() != null ? pageDTO.getList().size() : 0);
            return Result.success(pageDTO);
        } catch (Exception e) {
            log.error("查询商品分页失败: {}", e.getMessage(), e);
            return Result.error("查询商品失败: " + e.getMessage());
        }
    }

    @Operation(summary = "按店铺分页查询", description = "按店铺ID分页查询商品")
    @RequestMapping(value = "/select/page/byStore", method = {RequestMethod.GET, RequestMethod.POST})
    public Result<PageDTO<ProductDTO>> queryProductByStore(
            @Parameter(description = "页码", example = "1") @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @Parameter(description = "每页数量", example = "20") @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @Parameter(description = "是否升序", example = "true") @RequestParam(value = "isAsc", required = false) Boolean isAsc,
            @Parameter(description = "排序字段", example = "createTime") @RequestParam(value = "sortBy", required = false) String sortBy,
            @RequestParam("storeId") Long storeId) {
        if (storeId == null) {
            return Result.error("缺少店铺ID");
        }
        // 创建PageQuery对象
        PageQuery query = new PageQuery();
        if (pageNo != null) query.setPageNo(pageNo);
        if (pageSize != null) query.setPageSize(pageSize);
        if (isAsc != null) query.setIsAsc(isAsc);
        if (sortBy != null) query.setSortBy(sortBy);
        
        LambdaQueryWrapper<Product> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Product::getStoreId, storeId)
                .ne(Product::getStatus, ProductStatusConstant.DELETE)
                .orderByDesc(Product::getUpdateTime);
        Page<Product> result = productService.page(query.toMpPage("update_time", false), wrapper);
        return Result.success(PageDTO.of(result, ProductDTO.class));
    }

    @Operation(summary = "分类分页查询", description = "按分类分页查询商品")
    @GetMapping("/select/page/{categoryId}")
    public Result<PageDTO<ProductDTO>> queryProductWithCategoryByPage(
            @Parameter(description = "页码", example = "1") @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @Parameter(description = "每页数量", example = "20") @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @Parameter(description = "是否升序", example = "true") @RequestParam(value = "isAsc", required = false) Boolean isAsc,
            @Parameter(description = "排序字段", example = "createTime") @RequestParam(value = "sortBy", required = false) String sortBy,
            @Parameter(description = "分类ID", required = true, example = "101")
            @PathVariable Long categoryId) {
        // 创建PageQuery对象
        PageQuery query = new PageQuery();
        if (pageNo != null) query.setPageNo(pageNo);
        if (pageSize != null) query.setPageSize(pageSize);
        if (isAsc != null) query.setIsAsc(isAsc);
        if (sortBy != null) query.setSortBy(sortBy);
        
        log.info("按类型：{}查找商品：pageNo={}, pageSize={}, isAsc={}, sortBy={}", 
                categoryId, pageNo, pageSize, isAsc, sortBy);
        return Result.success(productService.queryProductWithCategoryByPage(query, categoryId));
    }



    private ProductDTO convertToDTO(Product product) {
        ProductDTO dto = new ProductDTO();
        BeanUtil.copyProperties(product, dto);
        return dto;
    }

    @GetMapping("/check/{productId}")
    public boolean checkProductExists(@PathVariable Long productId) {
        boolean exists = productService.checkProductExists(productId);
        return exists;
    }
    
    @GetMapping("/store/count")
    @Operation(summary = "统计店铺商品数量")
    public Result<Integer> countByStore(@RequestParam("storeId") Long storeId) {
        Long count = productService.countByStoreId(storeId);
        return Result.success(count != null ? count.intValue() : 0);
    }
    
    @PutMapping("/updateStatus/{productId}")
    @Operation(summary = "更新商品状态")
    public Result<String> updateStatus(@PathVariable Long productId, @RequestBody ProductStatusDTO statusDTO) {
        productService.updateStatus(productId, statusDTO.getStatus());
        return Result.success("更新成功");
    }
}