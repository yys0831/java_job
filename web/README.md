# 前端说明（web）

基于 Vue 3 + TypeScript + Vite 的单页应用，包含**前台**与**后台管理**两部分。

## 一、技术栈

| 用途 | 选型 |
|---|---|
| 框架 | Vue 3（`<script setup>`） |
| 语言 | TypeScript 4.9 |
| 构建 | Vite 4 |
| 状态管理 | Pinia（`pinia-plugin-persistedstate` 做本地持久化） |
| UI 组件库 | Ant Design Vue 3 |
| 请求 | Axios（统一封装在 `src/api`） |
| 样式 | Less |

## 二、目录说明

| 目录 | 说明 |
|---|---|
| `src/views/index` | 前台页面（首页、岗位详情、求职中心、招聘中心、用户中心、站内聊天等） |
| `src/views/admin` | 后台管理页面 |
| `src/api` | 接口封装 |
| `src/store` | Pinia 状态与全局常量（`constants.ts` 中的 `BASE_URL` 为后端地址；`modules/chat` 内持有全局单例的聊天长连接） |
| `src/router` | 路由配置与登录守卫 |
| `src/styles` | 全局样式与主题变量（品牌色等统一在 `:root` 变量中维护） |
| `src/utils` / `src/core` | 工具函数与核心逻辑 |

> 顶栏为 `position: fixed`，新增页面容器时记得补 `padding-top` 避免内容被遮挡。

## 三、开发

```bash
cd web
npm install
npm run dev
```

- 前台：`http://localhost:3000`
- 后台：`http://localhost:3000/index/admin`

接口地址在 `src/store/constants.ts` 中配置：

```ts
const BASE_URL = 'http://127.0.0.1:9200'
```

## 四、构建与部署

```bash
npm run build      # 产物输出到 dist/
npm run preview    # 本地预览构建产物
```

将 `dist/` 部署到 Nginx 等静态服务器即可。若前端与后端不同源，需在 Nginx 中配置反向代理，
或确保后端已开启跨域支持。

## 五、常见问题

| 现象 | 处理 |
|---|---|
| 接口 404 | 检查 `constants.ts` 的 `BASE_URL` 是否指向后端地址（注意后端上下文路径为 `/api`） |
| 接口跨域 | 确认后端跨域配置已生效；或将前后端部署在同一域名下 |
| 样式不生效 | 确认 `less` 依赖已安装，且 `vite.config.ts` 的样式配置未被改动 |
| 登录后跳回登录页 | 清空浏览器本地存储后重试（token 过期或与后端不一致） |
