import { createApp } from 'vue';
import App from './App.vue';
import router from './router';
import piniaStore from './store';

import bootstrap from './core/bootstrap';
// antd 样式改为本地打包引入。原先是 index.html 里从 CDN 同步加载的 <link>，
// 属于渲染阻塞资源，CDN 不通时首屏会一直白屏等待。
import 'ant-design-vue/dist/antd.css';
import '/@/styles/reset.less';
import '/@/styles/index.less';
import Antd from 'ant-design-vue';
import { createLogger } from '/@/utils/logger';

const log = createLogger('app');

const app = createApp(App);

// ---------------- 全局错误兜底 ----------------
// 这三处是"页面没反应、控制台却什么都没有"的常见来源：
//   ① 组件里抛了异常但被 Vue 吞掉（默认只在控制台留一行警告）；
//   ② Promise 忘了 catch，请求失败后静默无声；
//   ③ 图片/脚本加载失败（换 CDN 或换域名后最容易出现）。
// 统一接到 logger 上，排查时至少能看到"错在哪、什么错"。
app.config.errorHandler = (err: any, instance: any, info: string) => {
  log.error('组件运行异常（%s）', info, err);
};

window.addEventListener('unhandledrejection', (event: any) => {
  const reason = event && event.reason;
  log.error('未处理的 Promise 异常（多为接口失败后漏写 catch）：', reason);
});

// 第三个参数传 true 才能捕获资源加载失败 —— 资源的 error 事件不冒泡
window.addEventListener('error', (event: any) => {
  const target = event && event.target;
  if (target && target !== window && (target.src || target.href)) {
    log.error('静态资源加载失败：%s', target.src || target.href, target.tagName);
    return;
  }
  log.error('运行时脚本错误：%s%s', event && event.message,
    event && event.filename ? ` @ ${event.filename}:${event.lineno}` : '', event && event.error);
}, true);

app.use(Antd);
app.use(router);
app.use(piniaStore);
app.use(bootstrap)
app.mount('#app');
