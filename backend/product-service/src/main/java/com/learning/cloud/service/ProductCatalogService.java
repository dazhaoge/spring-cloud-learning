package com.learning.cloud.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.learning.cloud.client.InventoryClient;
import com.learning.cloud.entity.CatalogProduct;
import com.learning.cloud.mapper.CatalogProductMapper;
import com.learning.cloud.vo.ProductItemVo;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductCatalogService {
  private final CatalogProductMapper products;
  private final InventoryClient inventory;
  private final String internalToken;

  public ProductCatalogService(CatalogProductMapper products, InventoryClient inventory,
      @Value("${app.internal-token:local-internal-token}") String internalToken) {
    this.products = products;
    this.inventory = inventory;
    this.internalToken = internalToken;
  }

  public List<ProductItemVo> listActive() {
    return products.selectList(Wrappers.<CatalogProduct>lambdaQuery()
        .eq(CatalogProduct::getStatus, "ACTIVE").orderByAsc(CatalogProduct::getId))
        .stream().map(this::toVo).toList();
  }

  public List<ProductItemVo> listForManagement() {
    return products.selectList(Wrappers.<CatalogProduct>lambdaQuery().orderByAsc(CatalogProduct::getId))
        .stream().map(this::toVo).toList();
  }

  public ProductItemVo getActive(long productId) {
    CatalogProduct product = products.selectOne(Wrappers.<CatalogProduct>lambdaQuery()
        .eq(CatalogProduct::getId, productId).eq(CatalogProduct::getStatus, "ACTIVE"));
    if (product == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在或已下架");
    return toVo(product);
  }

  public ProductItemVo createDraft(String sku, String name, String description,
      BigDecimal price, int initialStock) {
    if (products.selectCount(Wrappers.<CatalogProduct>lambdaQuery().eq(CatalogProduct::getSku, sku)) > 0) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "SKU 已存在");
    }
    CatalogProduct product = new CatalogProduct();
    product.setSku(sku.trim());
    product.setName(name.trim());
    product.setDescription(description == null ? "" : description.trim());
    product.setPrice(price.setScale(2));
    product.setPriceVersion(1L);
    product.setStatus("DRAFT");
    products.insert(product);
    // 草稿先提交，再调用库存服务；初始化失败仍保留草稿，可通过单独接口安全重试。
    try {
      inventory.initialize(new InventoryClient.InitializeInventoryRequest(product.getId(), initialStock), internalToken);
    } catch (RuntimeException exception) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
          "商品草稿已创建但库存初始化失败，请稍后重试初始化", exception);
    }
    return toVo(product);
  }

  public void initializeInventory(long productId, int initialStock) {
    if (products.selectById(productId) == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在");
    }
    inventory.initialize(new InventoryClient.InitializeInventoryRequest(productId, initialStock), internalToken);
  }

  public ProductItemVo setPublished(long productId, boolean published) {
    CatalogProduct product = products.selectById(productId);
    if (product == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在");
    if (published && !inventory.exists(productId, internalToken)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "先初始化库存再上架");
    }
    product.setStatus(published ? "ACTIVE" : "OFF_SHELF");
    products.updateById(product);
    return toVo(product);
  }

  /** 给订单服务用的可信商品报价；购物车和浏览器提交的价格都不采信。 */
  public ProductItemVo quoteActiveProduct(long productId, String suppliedToken) {
    if (!internalToken.equals(suppliedToken)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "内部服务凭据无效");
    return getActive(productId);
  }

  private ProductItemVo toVo(CatalogProduct product) {
    return new ProductItemVo(product.getId(), product.getSku(), product.getName(),
        product.getDescription(), product.getPrice(), product.getPriceVersion(), product.getStatus());
  }
}
