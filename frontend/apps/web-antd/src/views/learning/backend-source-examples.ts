// `?raw` 把仓库中的真实源码作为字符串导入，避免教程代码与后端实现分叉。
import accountDockerfile from '../../../../../../backend/account-service/Dockerfile?raw';
import accountPasswordInitializer from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/config/AccountPasswordInitializer.java?raw';
import authController from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/controller/AuthController.java?raw';
import internalRbacController from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/controller/InternalRbacController.java?raw';
import rbacAdminController from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/controller/RbacAdminController.java?raw';
import jwtAuthFilter from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/security/JwtAuthFilter.java?raw';
import accountSecurityConfig from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/security/SecurityConfig.java?raw';
import accountAuthService from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/service/impl/AccountAuthServiceImpl.java?raw';
import rbacService from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/service/impl/RbacServiceImpl.java?raw';
import tokenRevocationService from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/service/TokenRevocationService.java?raw';
import revokedTokenMapper from '../../../../../../backend/account-service/src/main/java/com/learning/cloud/mapper/RevokedTokenMapper.java?raw';
import accountApplication from '../../../../../../backend/account-service/src/main/resources/application.yml?raw';
import schemaSql from '../../../../../../backend/account-service/src/main/resources/schema.sql?raw';
import jwtService from '../../../../../../backend/common/src/main/java/com/learning/cloud/JwtService.java?raw';
import formDockerfile from '../../../../../../backend/form-service/Dockerfile?raw';
import concurrencyExecutorConfig from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/config/ConcurrencyExecutorConfig.java?raw';
import accountRbacClient from '../../../../../../backend/common/src/main/java/com/learning/cloud/client/AccountRbacClient.java?raw';
import rabbitMqConfig from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/config/RabbitMqConfig.java?raw';
import formController from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/controller/FormController.java?raw';
import operationLogController from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/controller/OperationLogController.java?raw';
import formSaveDto from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/dto/FormSaveDto.java?raw';
import demoForm from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/entity/DemoForm.java?raw';
import operationLog from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/entity/OperationLog.java?raw';
import formApplication from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/FormServiceApplication.java?raw';
import demoFormMapper from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/mapper/DemoFormMapper.java?raw';
import formJwtAuthFilter from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/security/FormJwtAuthFilter.java?raw';
import formService from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/service/impl/FormServiceImpl.java?raw';
import operationLogService from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/service/impl/OperationLogServiceImpl.java?raw';
import productController from '../../../../../../backend/product-service/src/main/java/com/learning/cloud/controller/ProductController.java?raw';
import productCatalogService from '../../../../../../backend/product-service/src/main/java/com/learning/cloud/service/ProductCatalogService.java?raw';
import productApplicationConfig from '../../../../../../backend/product-service/src/main/resources/application.yml?raw';
import productSchema from '../../../../../../backend/product-service/src/main/resources/schema.sql?raw';
import cartController from '../../../../../../backend/cart-service/src/main/java/com/learning/cloud/controller/CartController.java?raw';
import cartItemMapper from '../../../../../../backend/cart-service/src/main/java/com/learning/cloud/mapper/CartItemMapper.java?raw';
import cartEventConsumer from '../../../../../../backend/cart-service/src/main/java/com/learning/cloud/service/CartEventConsumer.java?raw';
import cartService from '../../../../../../backend/cart-service/src/main/java/com/learning/cloud/service/CartService.java?raw';
import cartSchema from '../../../../../../backend/cart-service/src/main/resources/schema.sql?raw';
import orderController from '../../../../../../backend/order-service/src/main/java/com/learning/cloud/controller/OrderController.java?raw';
import orderMapper from '../../../../../../backend/order-service/src/main/java/com/learning/cloud/mapper/CommerceOrderMapper.java?raw';
import orderItemEntity from '../../../../../../backend/order-service/src/main/java/com/learning/cloud/entity/CommerceOrderItem.java?raw';
import orderCheckoutService from '../../../../../../backend/order-service/src/main/java/com/learning/cloud/service/OrderCheckoutService.java?raw';
import orderWriteService from '../../../../../../backend/order-service/src/main/java/com/learning/cloud/service/OrderWriteService.java?raw';
import orderWorkflowService from '../../../../../../backend/order-service/src/main/java/com/learning/cloud/service/OrderWorkflowService.java?raw';
import orderOutboxRelay from '../../../../../../backend/order-service/src/main/java/com/learning/cloud/service/OrderOutboxRelay.java?raw';
import orderExpirationScheduler from '../../../../../../backend/order-service/src/main/java/com/learning/cloud/service/OrderExpirationScheduler.java?raw';
import orderApplicationConfig from '../../../../../../backend/order-service/src/main/resources/application.yml?raw';
import orderSchema from '../../../../../../backend/order-service/src/main/resources/schema.sql?raw';
import inventoryService from '../../../../../../backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryService.java?raw';
import inventoryProcessingGate from '../../../../../../backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryProcessingGate.java?raw';
import inventoryCommandConsumer from '../../../../../../backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryCommandConsumer.java?raw';
import inventoryOutboxRelay from '../../../../../../backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryOutboxRelay.java?raw';
import inventoryApplicationConfig from '../../../../../../backend/inventory-service/src/main/resources/application.yml?raw';
import inventorySchema from '../../../../../../backend/inventory-service/src/main/resources/schema.sql?raw';
import paymentController from '../../../../../../backend/payment-service/src/main/java/com/learning/cloud/controller/PaymentController.java?raw';
import paymentService from '../../../../../../backend/payment-service/src/main/java/com/learning/cloud/service/PaymentService.java?raw';
import paymentWriteService from '../../../../../../backend/payment-service/src/main/java/com/learning/cloud/service/PaymentWriteService.java?raw';
import paymentMapper from '../../../../../../backend/payment-service/src/main/java/com/learning/cloud/mapper/PaymentMapper.java?raw';
import paymentCommandConsumer from '../../../../../../backend/payment-service/src/main/java/com/learning/cloud/service/PaymentCommandConsumer.java?raw';
import paymentOutboxRelay from '../../../../../../backend/payment-service/src/main/java/com/learning/cloud/service/PaymentOutboxRelay.java?raw';
import paymentApplicationConfig from '../../../../../../backend/payment-service/src/main/resources/application.yml?raw';
import paymentSchema from '../../../../../../backend/payment-service/src/main/resources/schema.sql?raw';
import commerceDatabaseSetup from '../../../../../../backend/db/commerce-databases.sql?raw';
import formItemVo from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/vo/FormItemVo.java?raw';
import formApplicationConfig from '../../../../../../backend/form-service/src/main/resources/application.yml?raw';
import gatewayDockerfile from '../../../../../../backend/gateway-service/Dockerfile?raw';
import frontendDockerfile from '../../../../../../frontend/Dockerfile?raw';
import frontendDockerignore from '../../../../../../frontend/Dockerfile.dockerignore?raw';
import frontendNginxTemplate from '../../../../../../frontend/deploy/default.conf.template?raw';
import frontendProductionEnv from '../../../../../../frontend/apps/web-antd/.env.production?raw';
import frontendKubernetes from '../../../../../../deploy/k8s/frontend.yaml?raw';
import gatewayApplication from '../../../../../../backend/gateway-service/src/main/java/com/learning/cloud/GatewayServiceApplication.java?raw';
import gatewayApplicationConfig from '../../../../../../backend/gateway-service/src/main/resources/application.yml?raw';
import aiChatController from '../../../../../../backend/ai-service/src/main/java/com/learning/cloud/controller/AiChatController.java?raw';
import aiChatService from '../../../../../../backend/ai-service/src/main/java/com/learning/cloud/service/AiChatService.java?raw';
import aiChatSourceVo from '../../../../../../backend/ai-service/src/main/java/com/learning/cloud/vo/ChatSourceVo.java?raw';
import ragContextService from '../../../../../../backend/ai-service/src/main/java/com/learning/cloud/service/RagContextService.java?raw';
import aiApplicationConfig from '../../../../../../backend/ai-service/src/main/resources/application.yml?raw';
import aiSchema from '../../../../../../backend/ai-service/src/main/resources/schema.sql?raw';
import knowledgeController from '../../../../../../backend/knowledge-service/src/main/java/com/learning/cloud/controller/KnowledgeController.java?raw';
import knowledgeIngestionService from '../../../../../../backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeIngestionService.java?raw';
import knowledgeMaintenanceService from '../../../../../../backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeMaintenanceService.java?raw';
import difyKnowledgeClient from '../../../../../../backend/knowledge-service/src/main/java/com/learning/cloud/service/DifyKnowledgeClient.java?raw';
import knowledgeQueueConfig from '../../../../../../backend/knowledge-service/src/main/java/com/learning/cloud/config/KnowledgeQueueConfig.java?raw';
import knowledgeApplication from '../../../../../../backend/knowledge-service/src/main/java/com/learning/cloud/KnowledgeServiceApplication.java?raw';
import knowledgeApplicationConfig from '../../../../../../backend/knowledge-service/src/main/resources/application.yml?raw';
import knowledgeSchema from '../../../../../../backend/knowledge-service/src/main/resources/schema.sql?raw';
import learningModule from './module.vue?raw';
import projectReadme from '../../../../../../README.md?raw';
import projectCompose from '../../../../../../compose.yaml?raw';

export const backendSourceCode: Readonly<Record<string, string>> = {
  'backend/account-service/Dockerfile': accountDockerfile,
  'backend/account-service/src/main/java/com/learning/cloud/config/AccountPasswordInitializer.java': accountPasswordInitializer,
  'backend/account-service/src/main/java/com/learning/cloud/controller/AuthController.java': authController,
  'backend/account-service/src/main/java/com/learning/cloud/controller/InternalRbacController.java': internalRbacController,
  'backend/account-service/src/main/java/com/learning/cloud/controller/RbacAdminController.java': rbacAdminController,
  'backend/account-service/src/main/java/com/learning/cloud/security/JwtAuthFilter.java': jwtAuthFilter,
  'backend/account-service/src/main/java/com/learning/cloud/security/SecurityConfig.java': accountSecurityConfig,
  'backend/account-service/src/main/java/com/learning/cloud/service/impl/AccountAuthServiceImpl.java': accountAuthService,
  'backend/account-service/src/main/java/com/learning/cloud/service/impl/RbacServiceImpl.java': rbacService,
  'backend/account-service/src/main/java/com/learning/cloud/service/TokenRevocationService.java': tokenRevocationService,
  'backend/account-service/src/main/java/com/learning/cloud/mapper/RevokedTokenMapper.java': revokedTokenMapper,
  'backend/account-service/src/main/resources/application.yml': accountApplication,
  'backend/account-service/src/main/resources/schema.sql': schemaSql,
  'backend/common/src/main/java/com/learning/cloud/JwtService.java': jwtService,
  'backend/form-service/Dockerfile': formDockerfile,
  'backend/form-service/src/main/java/com/learning/cloud/config/ConcurrencyExecutorConfig.java': concurrencyExecutorConfig,
  'backend/common/src/main/java/com/learning/cloud/client/AccountRbacClient.java': accountRbacClient,
  'backend/form-service/src/main/java/com/learning/cloud/config/RabbitMqConfig.java': rabbitMqConfig,
  'backend/form-service/src/main/java/com/learning/cloud/controller/FormController.java': formController,
  'backend/form-service/src/main/java/com/learning/cloud/controller/OperationLogController.java': operationLogController,
  'backend/form-service/src/main/java/com/learning/cloud/dto/FormSaveDto.java': formSaveDto,
  'backend/form-service/src/main/java/com/learning/cloud/entity/DemoForm.java': demoForm,
  'backend/form-service/src/main/java/com/learning/cloud/entity/OperationLog.java': operationLog,
  'backend/form-service/src/main/java/com/learning/cloud/FormServiceApplication.java': formApplication,
  'backend/form-service/src/main/java/com/learning/cloud/mapper/DemoFormMapper.java': demoFormMapper,
  'backend/form-service/src/main/java/com/learning/cloud/security/FormJwtAuthFilter.java': formJwtAuthFilter,
  'backend/form-service/src/main/java/com/learning/cloud/service/impl/FormServiceImpl.java': formService,
  'backend/form-service/src/main/java/com/learning/cloud/service/impl/OperationLogServiceImpl.java': operationLogService,
  'backend/product-service/src/main/java/com/learning/cloud/controller/ProductController.java': productController,
  'backend/product-service/src/main/java/com/learning/cloud/service/ProductCatalogService.java': productCatalogService,
  'backend/product-service/src/main/resources/application.yml': productApplicationConfig,
  'backend/product-service/src/main/resources/schema.sql': productSchema,
  'backend/cart-service/src/main/java/com/learning/cloud/controller/CartController.java': cartController,
  'backend/cart-service/src/main/java/com/learning/cloud/mapper/CartItemMapper.java': cartItemMapper,
  'backend/cart-service/src/main/java/com/learning/cloud/service/CartEventConsumer.java': cartEventConsumer,
  'backend/cart-service/src/main/java/com/learning/cloud/service/CartService.java': cartService,
  'backend/cart-service/src/main/resources/schema.sql': cartSchema,
  'backend/order-service/src/main/java/com/learning/cloud/controller/OrderController.java': orderController,
  'backend/order-service/src/main/java/com/learning/cloud/mapper/CommerceOrderMapper.java': orderMapper,
  'backend/order-service/src/main/java/com/learning/cloud/entity/CommerceOrderItem.java': orderItemEntity,
  'backend/order-service/src/main/java/com/learning/cloud/service/OrderCheckoutService.java': orderCheckoutService,
  'backend/order-service/src/main/java/com/learning/cloud/service/OrderWriteService.java': orderWriteService,
  'backend/order-service/src/main/java/com/learning/cloud/service/OrderWorkflowService.java': orderWorkflowService,
  'backend/order-service/src/main/java/com/learning/cloud/service/OrderOutboxRelay.java': orderOutboxRelay,
  'backend/order-service/src/main/java/com/learning/cloud/service/OrderExpirationScheduler.java': orderExpirationScheduler,
  'backend/order-service/src/main/resources/application.yml': orderApplicationConfig,
  'backend/order-service/src/main/resources/schema.sql': orderSchema,
  'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryService.java': inventoryService,
  'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryProcessingGate.java': inventoryProcessingGate,
  'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryCommandConsumer.java': inventoryCommandConsumer,
  'backend/inventory-service/src/main/java/com/learning/cloud/service/InventoryOutboxRelay.java': inventoryOutboxRelay,
  'backend/inventory-service/src/main/resources/application.yml': inventoryApplicationConfig,
  'backend/inventory-service/src/main/resources/schema.sql': inventorySchema,
  'backend/payment-service/src/main/java/com/learning/cloud/controller/PaymentController.java': paymentController,
  'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentService.java': paymentService,
  'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentWriteService.java': paymentWriteService,
  'backend/payment-service/src/main/java/com/learning/cloud/mapper/PaymentMapper.java': paymentMapper,
  'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentCommandConsumer.java': paymentCommandConsumer,
  'backend/payment-service/src/main/java/com/learning/cloud/service/PaymentOutboxRelay.java': paymentOutboxRelay,
  'backend/payment-service/src/main/resources/application.yml': paymentApplicationConfig,
  'backend/payment-service/src/main/resources/schema.sql': paymentSchema,
  'backend/db/commerce-databases.sql': commerceDatabaseSetup,
  'backend/form-service/src/main/java/com/learning/cloud/vo/FormItemVo.java': formItemVo,
  'backend/form-service/src/main/resources/application.yml': formApplicationConfig,
  'backend/gateway-service/Dockerfile': gatewayDockerfile,
  'frontend/Dockerfile': frontendDockerfile,
  'frontend/Dockerfile.dockerignore': frontendDockerignore,
  'frontend/deploy/default.conf.template': frontendNginxTemplate,
  'frontend/apps/web-antd/.env.production': frontendProductionEnv,
  'deploy/k8s/frontend.yaml': frontendKubernetes,
  'backend/gateway-service/src/main/java/com/learning/cloud/GatewayServiceApplication.java': gatewayApplication,
  'backend/gateway-service/src/main/resources/application.yml': gatewayApplicationConfig,
  'backend/ai-service/src/main/java/com/learning/cloud/controller/AiChatController.java': aiChatController,
  'backend/ai-service/src/main/java/com/learning/cloud/service/AiChatService.java': aiChatService,
  'backend/ai-service/src/main/java/com/learning/cloud/vo/ChatSourceVo.java': aiChatSourceVo,
  'backend/ai-service/src/main/java/com/learning/cloud/service/RagContextService.java': ragContextService,
  'backend/ai-service/src/main/resources/application.yml': aiApplicationConfig,
  'backend/ai-service/src/main/resources/schema.sql': aiSchema,
  'backend/knowledge-service/src/main/java/com/learning/cloud/controller/KnowledgeController.java': knowledgeController,
  'backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeIngestionService.java': knowledgeIngestionService,
  'backend/knowledge-service/src/main/java/com/learning/cloud/service/KnowledgeMaintenanceService.java': knowledgeMaintenanceService,
  'backend/knowledge-service/src/main/java/com/learning/cloud/service/DifyKnowledgeClient.java': difyKnowledgeClient,
  'backend/knowledge-service/src/main/java/com/learning/cloud/config/KnowledgeQueueConfig.java': knowledgeQueueConfig,
  'backend/knowledge-service/src/main/java/com/learning/cloud/KnowledgeServiceApplication.java': knowledgeApplication,
  'backend/knowledge-service/src/main/resources/application.yml': knowledgeApplicationConfig,
  'backend/knowledge-service/src/main/resources/schema.sql': knowledgeSchema,
  'frontend/apps/web-antd/src/views/learning/module.vue': learningModule,
  'README.md': projectReadme,
  'compose.yaml': projectCompose,
};
