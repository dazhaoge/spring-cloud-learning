package com.learning.cloud.controller;

import com.learning.cloud.service.ProductCatalogService;
import com.learning.cloud.vo.ProductItemVo;
import com.learning.cloud.web.InternalApiToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 服务间报价入口；共享网关不暴露此路径，且仍校验独立内部凭据。 */
@RestController
@RequestMapping("/internal/products")
public class ProductInternalController {
  private final ProductCatalogService products;
  private final InternalApiToken token;

  public ProductInternalController(ProductCatalogService products, InternalApiToken token) {
    this.products = products;
    this.token = token;
  }

  @GetMapping("/{productId}")
  public ProductItemVo quote(@PathVariable long productId,
      @RequestHeader("X-Internal-Token") String internalToken) {
    token.require(internalToken);
    return products.getActive(productId);
  }
}
