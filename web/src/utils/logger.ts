/**
 * 统一前端日志工具（各功能模块共用）。
 *
 * <p><b>为什么需要它：</b>项目里原本散落着上百处裸 {@code console.log}，
 * 既没有日志级别、也没有模块标识，生产环境还照样往控制台刷 ——
 * 出了问题只能靠"猜"和"翻代码"。本工具提供四件事：</p>
 * <ol>
 *   <li><b>模块前缀</b>：按功能模块创建 logger，每条日志都带着模块名，
 *       一眼能看出是"聊天"还是"投递"打出来的；</li>
 *   <li><b>日志级别</b>：debug &lt; info &lt; warn &lt; error，低于当前级别的
 *       连字符串都不拼，几乎零开销；</li>
 *   <li><b>时间戳</b>：方便和浏览器 Network 面板、后端日志按时间对齐；</li>
 *   <li><b>运行时开关</b>：排查线上问题时不必重新打包，在浏览器控制台执行
 *       <pre>localStorage.setItem('app.log.level', 'debug')</pre>
 *       再刷新页面即可打开全部日志；<pre>localStorage.removeItem('app.log.level')</pre> 还原。</li>
 * </ol>
 *
 * <p><b>默认级别的选择：</b>开发环境 debug（全开）；生产环境 info ——
 * 于是"请求成功"这类高频日志（debug）不会输出，只保留失败、告警与异常，
 * 既留住了排查能力，又不会把用户控制台刷满。</p>
 *
 * <p><b>用法：</b></p>
 * <pre>
 *   import {createLogger} from '/@/utils/logger'
 *   const log = createLogger('chat')
 *   log.info('会话已建立 conversationId=%s', id)
 *   log.error('消息发送失败', err)
 * </pre>
 */

export type LogLevel = 'debug' | 'info' | 'warn' | 'error';

/** 级别权重：只有权重大于等于当前级别的日志才会输出 */
const LEVEL_WEIGHT: Record<LogLevel, number> = {
  debug: 10,
  info: 20,
  warn: 30,
  error: 40,
};

/** localStorage 中保存级别的键名（运行时开关） */
export const LOG_LEVEL_KEY = 'app.log.level';

/** 各级别在控制台里的前缀样式 */
const LEVEL_STYLE: Record<LogLevel, string> = {
  debug: 'color:#8c8c8c',
  info: 'color:#0aa5a5;font-weight:600',
  warn: 'color:#d48806;font-weight:600',
  error: 'color:#cf1322;font-weight:600',
};

/** 记忆化当前级别，避免每条日志都去读 localStorage */
let currentLevel: LogLevel | null = null;

function isValidLevel(value: any): value is LogLevel {
  return typeof value === 'string' && Object.prototype.hasOwnProperty.call(LEVEL_WEIGHT, value);
}

/**
 * 判断是否处于开发环境。
 *
 * <p>⚠️ 这里刻意<b>不</b>写成 {@code (import.meta as any)?.env?.DEV}：
 * 那种写法在本项目的构建链里会失效（可选链让构建期的常量替换识别不到），
 * 结果是"开发环境也被当成生产"，debug 级别的日志（请求日志、路由日志）
 * 一条都打不出来 —— 排查日志的工具自己把日志吞了，最难查的就是这种。</p>
 *
 * <p>取不到构建期变量时按主机名兜底：本地开发一定是 localhost / 127.0.0.1。</p>
 */
function detectDev(): boolean {
  try {
    const env: any = (import.meta as any).env;
    if (env && typeof env.DEV === 'boolean') {
      return env.DEV;
    }
  } catch (e) {
    // 某些环境没有 import.meta，忽略
  }
  if (typeof location !== 'undefined' && location.hostname) {
    return /^(localhost|127\.0\.0\.1|\[::1\]|0\.0\.0\.0)$/.test(location.hostname);
  }
  return false;
}

/** 读取当前生效的日志级别 */
export function getLevel(): LogLevel {
  if (currentLevel) {
    return currentLevel;
  }
  let saved: string | null = null;
  try {
    saved = localStorage.getItem(LOG_LEVEL_KEY);
  } catch (e) {
    // 隐私模式 / 禁用存储时 localStorage 会抛异常，忽略即可
  }
  if (isValidLevel(saved)) {
    currentLevel = saved;
  } else {
    // 开发环境全开，生产环境只保留 info 及以上
    currentLevel = detectDev() ? 'debug' : 'info';
  }
  return currentLevel;
}

/**
 * 调整日志级别。
 *
 * @param level 目标级别；传 null 表示清除手动设置、回退到默认级别
 * @param persist 是否写入 localStorage（默认 true，刷新后依然生效）
 */
export function setLevel(level: LogLevel | null, persist = true): void {
  currentLevel = null;
  try {
    if (level === null) {
      localStorage.removeItem(LOG_LEVEL_KEY);
    } else if (persist) {
      localStorage.setItem(LOG_LEVEL_KEY, level);
    }
  } catch (e) {
    // 存储不可用时仍然让本次会话生效
  }
  if (level !== null) {
    currentLevel = level;
  }
}

/** 判断某个级别是否会输出，调用方可借此跳过高开销的日志拼装 */
export function isEnabled(level: LogLevel): boolean {
  return LEVEL_WEIGHT[level] >= LEVEL_WEIGHT[getLevel()];
}

/** 生成 HH:mm:ss.SSS 形式的时间戳 */
function timestamp(): string {
  const d = new Date();
  const pad = (n: number, len = 2) => String(n).padStart(len, '0');
  return `${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}.${pad(d.getMilliseconds(), 3)}`;
}

/** 尽量把任意值变成简短字符串；对象用 JSON，循环引用等异常情况退回 String */
function stringify(value: any): string {
  if (value === null || value === undefined) {
    return String(value);
  }
  if (typeof value === 'object') {
    try {
      return JSON.stringify(value);
    } catch (e) {
      return Object.prototype.toString.call(value);
    }
  }
  return String(value);
}

/**
 * 自己完成 %s/%d 这类占位符替换。
 *
 * <p>为什么不让 console 自己格式化：我们为了让日志带模块前缀和时间戳，
 * 已经把第一段文案（含 {@code %c} 样式指令）作为首个参数传进去了，
 * 浏览器只会对<b>第一个参数</b>做占位符替换，写在后面的 {@code %s}
 * 会原样显示成 "%s"，日志读起来就残了。所以这里先手工拼好正文，
 * 剩余的"对象参数"继续交给 console —— 这样它们在控制台里仍然可以展开。</p>
 */
function formatArgs(args: any[]): { text: string; rest: any[] } {
  if (!args.length || typeof args[0] !== 'string') {
    return {text: '', rest: args};
  }
  const template = args[0];
  if (!/%[sdifjoO]/.test(template)) {
    return {text: template, rest: args.slice(1)};
  }
  let consumed = 0;
  const text = template.replace(/%[sdifjoO]/g, (token) => {
    const index = consumed + 1;
    if (index >= args.length) {
      return token;   // 没有对应参数，保持原样
    }
    consumed = index;
    return stringify(args[index]);
  });
  return {text, rest: args.slice(consumed + 1)};
}

function write(level: LogLevel, module: string, args: any[]): void {
  if (!isEnabled(level)) {
    return;
  }
  const head = `%c${timestamp()} [${module}]`;
  const style = LEVEL_STYLE[level];
  const {text, rest} = formatArgs(args);
  // debug 刻意走 console.log：Chrome 默认不展开 Verbose，用 console.debug
  // 会出现"代码里明明打了日志、控制台却看不到"的假象。
  const sink = level === 'debug' ? console.log : console[level];
  try {
    if (text) {
      sink.call(console, `${head} ${text}`, style, ...rest);
    } else {
      sink.call(console, head, style, ...rest);
    }
  } catch (e) {
    // 某些环境（如老版 jsdom）拿不到 console，兜底到 log
    console.log(`${timestamp()} [${module}] ${text}`, ...rest);
  }
}

export interface Logger {
  debug(...args: any[]): void;

  info(...args: any[]): void;

  warn(...args: any[]): void;

  error(...args: any[]): void;
}

/**
 * 创建一个带模块前缀的 logger。
 *
 * @param module 模块名，会出现在每条日志里，如 'http' / 'chat' / 'post'
 */
export function createLogger(module: string): Logger {
  return {
    debug: (...args: any[]) => write('debug', module, args),
    info: (...args: any[]) => write('info', module, args),
    warn: (...args: any[]) => write('warn', module, args),
    error: (...args: any[]) => write('error', module, args),
  };
}

/** 默认 logger，模块名为 app */
export const logger = createLogger('app');

// 挂到 window 上，现场排查时可直接在控制台执行：
//   __logger.setLevel('debug')
if (typeof window !== 'undefined') {
  (window as any).__logger = { createLogger, setLevel, getLevel, isEnabled, LOG_LEVEL_KEY };
}

export default logger;
