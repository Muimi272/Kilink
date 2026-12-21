<div align="center">
    <h1>Kilink</h1>
      <img src="src/main/resources/static/images/logo.svg" 
        alt="Kilink logo" width="48" height="48">
  <p>一个轻量、可自托管的短链接服务。</p>

[![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1.0-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Version](https://img.shields.io/badge/Version-1.2.2-2563eb)](pom.xml)
[![License](https://img.shields.io/badge/License-GPLv3-1f6feb)](LICENSE)
</div>

## 简介

Kilink 1.2.2 使用 Spring Boot、SQLite 和 Thymeleaf 构建，为个人服务器和小型部署场景提供带有效期的短链接生成、跳转、审计日志与后台管理能力。项目无需独立数据库服务或前端构建工具，克隆后即可通过
Maven Wrapper 运行。

## 功能

- 生成固定长度的随机短码，支持永久有效或设置 1–365 天有效期。
- 对相同目标地址复用已有短码，并按请求延长有效期。
- 转发访问短链时携带的查询参数。
- 使用 Caffeine 缓存热点短链和 IP 请求计数。
- 使用 Bloom Filter 过滤不存在的短码，避免缓存穿透。
- 按 IP 进行基础频率限制，并支持后台黑名单管理。
- 分页记录短链访问、创建/复用/续期及后台管理操作。
- 定期清理过期短链、访问日志和创建日志，并同步失效缓存。
- 在后台启用或停用短链，并在状态变更后立即失效对应缓存。
- 使用 Spring Security 提供管理员登录、会话和 CSRF 防护。
- 提供响应式管理界面、深浅主题和本地托管字体。

## 技术栈

| 组件                   | 用途                   |
|------------------------|------------------------|
| Java 21                | 运行时与语言版本       |
| Spring Boot 4.1        | 应用框架               |
| Spring MVC + Thymeleaf | Web 接口与服务端页面   |
| Spring Security        | 管理员认证和访问控制   |
| Spring Data JPA        | 数据访问               |
| SQLite                 | 持久化存储             |
| Caffeine               | 热点短链缓存和请求计数 |
| Maven Wrapper          | 构建与运行             |

## 环境要求

- JDK 21 或更高版本
- Git

无需预先安装 Maven，仓库已包含 Maven Wrapper。

## 快速开始

### 1. 获取项目

```bash
git clone https://github.com/Muimi272/Kilink.git
cd Kilink
```

### 2. 初始化管理员

管理员初始化是显式操作。首次运行前应设置自己的账号和强密码，并只在需要创建或重置管理员时启用 `KilinkUpdate`。

Linux / macOS：

```bash
export KilinkAdminUsername="your-admin"
export KilinkAdminPassword="replace-with-a-strong-password"
export KilinkUpdate="true"
export KilinkCookieSecure="true" # 如果使用 HTTPS
./mvnw spring-boot:run
```

Windows PowerShell：

```powershell
$env:KilinkAdminUsername = "your-admin"
$env:KilinkAdminPassword = "replace-with-a-strong-password"
$env:KilinkUpdate = "true"
$env:KilinkCookieSecure = "true" # 如果使用 HTTPS
.\mvnw.cmd spring-boot:run
```

初始化成功后停止应用，并移除 `KilinkUpdate` 或将其设置为 `false`。之后正常启动：

```bash
./mvnw spring-boot:run
```

```powershell
Remove-Item Env:KilinkUpdate -ErrorAction SilentlyContinue
.\mvnw.cmd spring-boot:run
```

> [!WARNING]
> `KilinkUpdate=true` 会删除现有管理员并根据当前环境变量重新创建账号。不要在日常运行或生产部署中长期启用它，也不要使用默认账号密码公开部署。

### 3. 访问服务

- 首页：<http://localhost:8080/>
- 管理员登录：<http://localhost:8080/backLogin>

默认端口由 Spring Boot 使用 `8080`。如需修改，可通过标准 Spring Boot 配置设置 `server.port`。

## 配置

默认配置位于 `src/main/resources/application.properties`。所有 Spring Boot 属性都可以通过命令行参数、环境变量或外部配置覆盖。

| 属性或环境变量                  | 默认值      | 说明                                 |
|---------------------------------|-------------|--------------------------------------|
| `KilinkAdminUsername`           | `admin`     | 管理员初始化用户名                   |
| `KilinkAdminPassword`           | `123456`    | 管理员初始化密码，公开部署前必须覆盖 |
| `KilinkUpdate`                  | `false`     | 是否在启动时重建管理员               |
| `link.length`                   | `6`         | 随机短码长度                         |
| `link.pool`                     | `0-9A-Za-z` | 生成短码使用的字符池                 |
| `link.max-url-length`           | `256`       | 目标地址长度限制                     |
| `caffeine.limit-rate`           | `5`         | 单个 IP 在计数周期内允许的创建次数   |
| `caffeine.rate-cache-time`      | `5`         | IP 请求计数有效时间，单位为分钟      |
| `caffeine.rate-cache-size`      | `2000`      | IP 请求计数缓存最大条目数            |
| `caffeine.hot-link-cache-time`  | `120`       | 热点短链缓存空闲过期时间，单位为分钟 |
| `caffeine.hot-link-cache-size`  | `10000`     | 热点短链缓存最大条目数               |
| `log.visit-log-retention-days`  | `30`        | 访问日志保留天数                     |
| `log.create-log-retention-days` | `90`        | 创建日志保留天数                     |

修改 `link.length` 后，安全路由只接受新长度的短码。已有数据继续使用前，应确保长度配置与已有短码一致。

## API

公开接口返回统一 JSON 结构：

```json
{
  "data": "Ab3xYz",
  "message": "success",
  "timestamp": 1784570400000
}
```

### 创建短链

```http
POST /new
Content-Type: application/json

{
  "value": {
    "target": "https://example.com/path",
    "expirationDays": 30
  }
}
```

示例：

```bash
curl -X POST http://localhost:8080/new \
  -H "Content-Type: application/json" \
  -d '{"value":{"target":"https://example.com/path","expirationDays":30}}'
```

成功时 `data` 为生成的短码。地址必须使用 `http` 或 `https`，并通过服务端 URL 校验。`expirationDays` 必须是 `0`–`365` 的整数，其中
`0` 表示永久有效。目标地址已存在时会复用原短码；新的到期时间更晚时，服务会自动续期。

### 访问短链

```http
GET /{shortCode}
```

有效短码返回 `302 Found`。请求中附加的查询参数会合并到目标地址；无效、已停用、已过期或不存在的短码返回 `404`。

### 后台接口

后台接口位于 `/back/**`，要求管理员会话，修改操作同时受 CSRF 保护。推荐通过管理页面使用，不应直接暴露给未受信任的客户端。

| 方法与路径                 | 用途                 | 请求体或参数                                 |
|----------------------------|----------------------|----------------------------------------------|
| `GET /back/links`          | 获取全部短链         | 无                                           |
| `GET /back/link/{ip}`      | 按创建 IP 获取短链   | 路径参数 `ip`                                |
| `POST /back/link/ban`      | 停用短链             | `{"value": linkId}`                          |
| `POST /back/link/unban`    | 启用短链             | `{"value": linkId}`                          |
| `GET /back/ip/black`       | 获取 IP 黑名单       | 无                                           |
| `POST /back/ip/ban`        | 加入 IP 黑名单       | `{"value": "203.0.113.10"}`                  |
| `POST /back/ip/unban`      | 移出 IP 黑名单       | `{"value": "203.0.113.10"}`                  |
| `GET /back/log/visit`      | 分页获取访问日志     | `page`、`size` 等 Pageable 参数              |
| `GET /back/log/create`     | 分页获取创建日志     | `page`、`size` 等 Pageable 参数              |
| `GET /back/log/system`     | 分页获取系统日志     | `page`、`size` 等 Pageable 参数              |
| `POST /back/updateProfile` | 更新管理员账号和密码 | `name`、`password`、`newName`、`newPassword` |

## 安全说明

- 首次部署时必须覆盖默认管理员账号和密码。
- `KilinkUpdate` 仅用于管理员初始化或显式重置。
- IP 限流和黑名单属于基础防刷措施，不应视为对主动攻击的完整防护。
- 应用会读取常见代理转发头。部署在反向代理后时，应由代理覆盖这些请求头，并阻止客户端绕过代理直接访问应用。
- 目标 URL 由用户提供。访问短链前仍应将目标地址视为不受信任内容。
- 公开部署建议启用 HTTPS，并限制后台入口的网络访问范围。

## 项目结构

```text
.
├── .mvn/                         Maven Wrapper 配置
├── src/
│   ├── main/
│   │   ├── java/                 控制器、服务、数据访问与安全配置
│   │   └── resources/
│   │       ├── application.properties
│   │       ├── static/           样式、脚本、字体和图片资源
│   │       └── templates/        Thymeleaf 页面
│   └── test/                     自动化测试
├── mvnw
├── mvnw.cmd
└── pom.xml
```

## 开发

运行测试：

```bash
./mvnw test
```

Windows PowerShell：

```powershell
.\mvnw.cmd test
```

构建可执行包：

```bash
./mvnw clean package
```

提交改动前，请至少确保测试通过，并避免提交本地配置、凭据或运行数据。

## 贡献

1. Fork 本仓库并创建功能分支。
2. 保持改动聚焦，并为行为变化补充相应测试。
3. 确认构建和测试通过。
4. 提交 Pull Request，说明问题、方案和验证方式。

也可以通过 [GitHub Issues](https://github.com/Muimi272/Kilink/issues) 报告缺陷或提出建议。

## 字体许可

项目界面使用 JetBrains Mono 和 Noto Sans SC。字体文件保留各自的许可证文本：

- `src/main/resources/static/fonts/JETBRAINS_MONO_LICENSE`
- `src/main/resources/static/fonts/noto-sans-sc/LICENSE`

## 许可证

Kilink 以 [GNU General Public License v3.0](LICENSE) 发布。你可以在 GPLv3 条款下使用、修改和分发本项目；分发衍生作品时需要继续提供对应源代码并保留相同许可证。
