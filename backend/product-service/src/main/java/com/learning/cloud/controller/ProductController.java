package com.learning.cloud.controller;

import com.learning.cloud.dto.CreateProductRequest;
import com.learning.cloud.service.ProductCatalogService;
import com.learning.cloud.vo.ProductItemVo;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/store/products")
public class ProductController {
  private final ProductCatalogService products;
  public ProductController(ProductCatalogService products) { this.products = products; }

  @GetMapping
  public List<ProductItemVo> listActive() { return products.listActive(); }

  @GetMapping("/manage")
  @PreAuthorize("hasAuthority('product:manage')")
  public List<ProductItemVo> listForManagement() { return products.listForManagement(); }

  @GetMapping("/{productId}")
  public ProductItemVo getActive(@PathVariable long productId) { return products.getActive(productId); }

  @PostMapping
  @PreAuthorize("hasAuthority('product:manage')")
  public ProductItemVo create(@Valid @RequestBody CreateProductRequest request) {
    return products.createDraft(request.sku(), request.name(), request.description(),
        request.price(), request.initialStock());
  }

  @PostMapping("/{productId}/initialize-inventory")
  @PreAuthorize("hasAuthority('product:manage')")
  public void initializeInventory(@PathVariable long productId, @Valid @RequestBody InitializeStockRequest request) {
    products.initializeInventory(productId, request.initialStock());
  }

  @PatchMapping("/{productId}/publish")
  @PreAuthorize("hasAuthority('product:manage')")
  public ProductItemVo publish(@PathVariable long productId) { return products.setPublished(productId, true); }

  @PatchMapping("/{productId}/unpublish")
  @PreAuthorize("hasAuthority('product:manage')")
  public ProductItemVo unpublish(@PathVariable long productId) { return products.setPublished(productId, false); }

  public record InitializeStockRequest(@jakarta.validation.constraints.Min(0) int initialStock) {}
}
