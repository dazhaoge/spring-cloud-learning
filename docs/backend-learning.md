# 学习阶段与接口

本工程使用 Spring Cloud 多模块，网关、账号服务、表单服务分别作为独立 Spring Boot 应用启动。

## 当前后端示例

表单接口 `GET /api/forms?page=1&size=10&keyword=` 返回分页数据；`POST /api/forms` 新增；`PUT /api/forms/{id}` 修改；`DELETE /api/forms/{id}` 删除。Controller 位于 `backend/form-service/src/main/java/com/learning/cloud/FormController.java`，初始化表结构位于 `backend/account-service/src/main/resources/schema.sql`。

JWT 登录使用三个本地账号（`admin`、`vben`、`jack`，密码统一为 `123456`）；OAuth2 使用模拟授权确认和授权码换 token。账号服务提供 JWT 验签过滤器和数据库 RBAC；OAuth2 授权服务仍为本地模拟。`GET /api/users?page=1&size=10` 查询用户，`GET/PUT /api/users/me` 查询和更新个人资料，`POST /api/users/me/avatar` 上传头像。
