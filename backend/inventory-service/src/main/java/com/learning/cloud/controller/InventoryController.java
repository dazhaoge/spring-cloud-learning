package com.learning.cloud.controller;

import com.learning.cloud.dto.InventoryCommands;
import com.learning.cloud.service.InventoryService;
import com.learning.cloud.web.InternalApiToken;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/store/inventory")
public class InventoryController {
  private final InventoryService inventory;
  public InventoryController(InventoryService inventory) { this.inventory = inventory; }
  @GetMapping
  public List<InventoryCommands.Stock> stocks() { return inventory.stocks(); }
}

@RestController
@RequestMapping("/internal/inventory")
class InventoryInternalController {
  private final InventoryService inventory;
  private final InternalApiToken token;
  InventoryInternalController(InventoryService inventory, InternalApiToken token) {
    this.inventory = inventory;
    this.token = token;
  }
  @PostMapping
  public void initialize(@Valid @RequestBody InitializeInventoryRequest request,
      @RequestHeader("X-Internal-Token") String internalToken) {
    token.require(internalToken);
    inventory.initialize(new InventoryCommands.Initialize(request.productId(), request.initialStock()));
  }
  @GetMapping("/{productId}")
  public boolean exists(@org.springframework.web.bind.annotation.PathVariable long productId,
      @RequestHeader("X-Internal-Token") String internalToken) {
    token.require(internalToken);
    return inventory.exists(productId);
  }
  public record InitializeInventoryRequest(@Min(1) long productId, @Min(0) int initialStock) {}
}
