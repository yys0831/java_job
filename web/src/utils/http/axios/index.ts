import axios from 'axios';
import type { AxiosInstance, AxiosRequestConfig, AxiosResponse, AxiosError, InternalAxiosRequestConfig } from 'axios';
import { showMessage } from './status';
import { IResponse } from './type';
import { getToken } from '/@/utils/auth';
import { TokenPrefix } from '/@/utils/auth';
import {ADMIN_USER_TOKEN, USER_TOKEN, BASE_URL} from '/@/store/constants'
import {createLogger, isEnabled} from '/@/utils/logger'

/**
 * 请求层日志。
 *
 * <p>放在这里而不是每个 api/*.ts 里，是因为所有模块的请求都必经这条拦截链 ——
 * 一处埋点，全部功能模块（岗位、投递、聊天、简历、后台管理……）的调用
 * 与失败就都有迹可循了。日志里带上 method、url、耗时与业务返回码，
 * 遇到"页面没反应"时先看控制台就能判断是"请求没发出去"还是"后端返回失败"。</p>
 */
const log = createLogger('http');

/** 打印参数时需要脱敏的键名（不区分大小写） */
const SENSITIVE_KEY = /pass|pwd|token|secret/i;

const MAX_SUMMARY_LEN = 300;

/**
 * 生成请求参数的摘要字符串。
 *
 * <p>三个要点：①密码、token 之类的字段一律打码，日志是会被人看到的；
 * ②FormData（文件上传）只打印字段名，不打印内容；③超长内容截断，
 * 避免一条日志把控制台刷屏。</p>
 */
function summarize(value: any): string {
  if (value === undefined || value === null || value === '') {
    return '';
  }
  if (typeof FormData !== 'undefined' && value instanceof FormData) {
    const keys: string[] = [];
    value.forEach((_v, k) => keys.push(k));
    return `FormData{${keys.join(',')}}`;
  }
  if (typeof value !== 'object') {
    return String(value);
  }
  try {
    const masked: any = Array.isArray(value) ? [] : {};
    Object.keys(value).forEach(k => {
      masked[k] = SENSITIVE_KEY.test(k) ? '***' : value[k];
    });
    const json = JSON.stringify(masked);
    return json && json.length > MAX_SUMMARY_LEN ? json.slice(0, MAX_SUMMARY_LEN) + '…' : (json || '');
  } catch (e) {
    return '[参数无法序列化]';
  }
}

/** 距请求发出已过去多少毫秒；拿不到起始时间时返回 -1 */
function costOf(config: any): number {
  const start = config && config.__startTime;
  return start ? Date.now() - start : -1;
}

const service: AxiosInstance = axios.create({
  // baseURL: import.meta.env.BASE_URL + '',
  baseURL: BASE_URL + '',
  timeout: 15000,
});

// axios实例拦截请求
service.interceptors.request.use(
  (config: InternalAxiosRequestConfig) => {

    // 前后台各用各的 token：/admin 页面只带 ADMINTOKEN，其余页面只带 TOKEN。
    // 两边都带时后端按 TOKEN 优先，同浏览器同时登录前台普通用户和后台管理员会串身份。
    const isAdminPage = window.location.pathname.startsWith('/admin')
      || window.location.hash.startsWith('#/admin');
    if (isAdminPage) {
      config.headers.ADMINTOKEN = localStorage.getItem(ADMIN_USER_TOKEN) || '';
      config.headers.TOKEN = '';
    } else {
      config.headers.TOKEN = localStorage.getItem(USER_TOKEN) || '';
      config.headers.ADMINTOKEN = '';
    }

    // 打上起始时间戳，供响应日志计算耗时。
    // ⚠️ 上面赋值语句末尾的分号不能省：下一行以 "(" 开头，JS 的自动分号插入
    // 会把两行接成 `... (config).__startTime = ...`，
    // 报错信息会变成莫名其妙的 "localStorage.getItem(...) is not a function"。
    (config as any).__startTime = Date.now();

    if (isEnabled('debug')) {
      const params = summarize(config.params);
      const data = summarize(config.data);
      log.debug('→ %s %s%s%s',
        String(config.method || 'get').toUpperCase(),
        config.url,
        params ? ' params=' + params : '',
        data ? ' data=' + data : '');
    }

    return config;
  },
  (error: AxiosError) => {
    log.error('请求未发出：%s', error.message);
    return Promise.reject(error);
  },
);

// axios实例拦截响应
service.interceptors.response.use(
  (response: AxiosResponse) => {
    const cfg: any = response.config || {};
    const cost = costOf(cfg);
    const method = String(cfg.method || '').toUpperCase();
    const body: any = response.data || {};

    if(response.status == 200) {
      if(body.code == 0 || body.code == 200) {
        log.debug('← %s %s code=%s (%sms)', method, cfg.url, body.code, cost);
        return response
      }else {
        // 业务失败：后端已给出可读提示语，这里带上 traceId 方便和后端日志对上
        log.warn('← 业务失败 %s %s code=%s msg=%s trace=%s (%sms)',
          method, cfg.url, body.code, body.msg, body.trace || '-', cost);
        return Promise.reject(response.data)
      }
    } else {
      log.warn('← 非预期响应 %s %s status=%s (%sms)', method, cfg.url, response.status, cost);
      return Promise.reject(response.data)
    }
  },
  // 请求失败
  (error: any) => {
    const cfg: any = (error && error.config) || {};
    const cost = costOf(cfg);
    const method = String(cfg.method || '').toUpperCase();

    // 注意：服务没启动 / 网络断开 / 被跨域拦截时 error.response 是 undefined，
    // 原实现直接读 error.response.status 会再抛一个 TypeError，
    // 把真正的失败原因整个盖掉 —— 必须先判断再取。
    if (error && error.response) {
      log.error('✗ %s %s HTTP %s (%sms)', method, cfg.url, error.response.status, cost);
      if(error.response.status == 404) {
        // todo
      } else if(error.response.status == 403) {
        // todo
      }
    } else if (error && (error.code === 'ECONNABORTED' || String(error.message || '').includes('timeout'))) {
      log.error('✗ %s %s 请求超时（%sms）：请确认后端服务（%s）是否已启动', method, cfg.url, cost, BASE_URL);
    } else {
      log.error('✗ %s %s 无法连接服务：%s（请确认后端 %s 是否已启动）',
        method, cfg.url, (error && error.message) || '未知错误', BASE_URL);
    }
    return Promise.reject(error)
  },
);



const request = <T = any>(config: AxiosRequestConfig): Promise<T> => {
  const conf = config;
  return new Promise((resolve, reject) => {
    service.request<any, AxiosResponse<IResponse>>(conf).then((res: AxiosResponse<IResponse>) => {
      const data = res.data
      resolve(data as T);
    }).catch(err => {
      reject(err)
    });
  });
};

export function get<T = any>(config: AxiosRequestConfig): Promise<T> {
  return request({ ...config, method: 'GET' });
}

export function post<T = any>(config: AxiosRequestConfig): Promise<T> {
  return request({ ...config, method: 'POST' });
}

export default request;

export type { AxiosInstance, AxiosResponse };
