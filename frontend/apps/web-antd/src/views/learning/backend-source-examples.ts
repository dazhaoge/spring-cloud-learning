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
import accountApplication from '../../../../../../backend/account-service/src/main/resources/application.yml?raw';
import schemaSql from '../../../../../../backend/account-service/src/main/resources/schema.sql?raw';
import jwtService from '../../../../../../backend/common/src/main/java/com/learning/cloud/JwtService.java?raw';
import formDockerfile from '../../../../../../backend/form-service/Dockerfile?raw';
import concurrencyExecutorConfig from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/config/ConcurrencyExecutorConfig.java?raw';
import accountRbacClient from '../../../../../../backend/common/src/main/java/com/learning/cloud/client/AccountRbacClient.java?raw';
import rabbitMqConfig from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/config/RabbitMqConfig.java?raw';
import seckillActivityInitializer from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/config/SeckillActivityInitializer.java?raw';
import formController from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/controller/FormController.java?raw';
import operationLogController from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/controller/OperationLogController.java?raw';
import seckillController from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/controller/SeckillController.java?raw';
import formSaveDto from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/dto/FormSaveDto.java?raw';
import demoForm from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/entity/DemoForm.java?raw';
import operationLog from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/entity/OperationLog.java?raw';
import formApplication from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/FormServiceApplication.java?raw';
import demoFormMapper from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/mapper/DemoFormMapper.java?raw';
import seckillActivityMapper from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/mapper/SeckillActivityMapper.java?raw';
import formJwtAuthFilter from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/security/FormJwtAuthFilter.java?raw';
import formService from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/service/impl/FormServiceImpl.java?raw';
import operationLogService from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/service/impl/OperationLogServiceImpl.java?raw';
import seckillOrderConsumer from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillOrderConsumer.java?raw';
import seckillOrderProcessor from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillOrderProcessor.java?raw';
import seckillService from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillServiceImpl.java?raw';
import formItemVo from '../../../../../../backend/form-service/src/main/java/com/learning/cloud/vo/FormItemVo.java?raw';
import formApplicationConfig from '../../../../../../backend/form-service/src/main/resources/application.yml?raw';
import gatewayDockerfile from '../../../../../../backend/gateway-service/Dockerfile?raw';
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
  'backend/account-service/src/main/resources/application.yml': accountApplication,
  'backend/account-service/src/main/resources/schema.sql': schemaSql,
  'backend/common/src/main/java/com/learning/cloud/JwtService.java': jwtService,
  'backend/form-service/Dockerfile': formDockerfile,
  'backend/form-service/src/main/java/com/learning/cloud/config/ConcurrencyExecutorConfig.java': concurrencyExecutorConfig,
  'backend/common/src/main/java/com/learning/cloud/client/AccountRbacClient.java': accountRbacClient,
  'backend/form-service/src/main/java/com/learning/cloud/config/RabbitMqConfig.java': rabbitMqConfig,
  'backend/form-service/src/main/java/com/learning/cloud/config/SeckillActivityInitializer.java': seckillActivityInitializer,
  'backend/form-service/src/main/java/com/learning/cloud/controller/FormController.java': formController,
  'backend/form-service/src/main/java/com/learning/cloud/controller/OperationLogController.java': operationLogController,
  'backend/form-service/src/main/java/com/learning/cloud/controller/SeckillController.java': seckillController,
  'backend/form-service/src/main/java/com/learning/cloud/dto/FormSaveDto.java': formSaveDto,
  'backend/form-service/src/main/java/com/learning/cloud/entity/DemoForm.java': demoForm,
  'backend/form-service/src/main/java/com/learning/cloud/entity/OperationLog.java': operationLog,
  'backend/form-service/src/main/java/com/learning/cloud/FormServiceApplication.java': formApplication,
  'backend/form-service/src/main/java/com/learning/cloud/mapper/DemoFormMapper.java': demoFormMapper,
  'backend/form-service/src/main/java/com/learning/cloud/mapper/SeckillActivityMapper.java': seckillActivityMapper,
  'backend/form-service/src/main/java/com/learning/cloud/security/FormJwtAuthFilter.java': formJwtAuthFilter,
  'backend/form-service/src/main/java/com/learning/cloud/service/impl/FormServiceImpl.java': formService,
  'backend/form-service/src/main/java/com/learning/cloud/service/impl/OperationLogServiceImpl.java': operationLogService,
  'backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillOrderConsumer.java': seckillOrderConsumer,
  'backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillOrderProcessor.java': seckillOrderProcessor,
  'backend/form-service/src/main/java/com/learning/cloud/service/impl/SeckillServiceImpl.java': seckillService,
  'backend/form-service/src/main/java/com/learning/cloud/vo/FormItemVo.java': formItemVo,
  'backend/form-service/src/main/resources/application.yml': formApplicationConfig,
  'backend/gateway-service/Dockerfile': gatewayDockerfile,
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
};
