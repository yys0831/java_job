import {defineStore} from 'pinia';
import {BASE_URL, USER_ID, USER_TOKEN} from '/@/store/constants';
import {
  conversationsApi,
  messagesApi,
  openApi,
  readApi,
  sendApi,
  unreadApi,
} from '/@/api/chat';
import {createLogger} from '/@/utils/logger';

const log = createLogger('chat');

/**
 * 聊天状态管理（会话列表 / 当前会话消息 / 未读总数 / 长连接）。
 *
 * <p><b>为什么长连接要放在 store 里，而不是放在聊天页组件里？</b>
 * 顶栏需要显示未读角标、聊天页需要实时收消息，如果各自建一条 WebSocket，
 * 同一个用户就会有两条连接、收到两份推送。把连接提升到 store（全局单例），
 * 顶栏和聊天页共享同一条连接与同一份未读总数，既省资源又不会出现
 * "页面上的角标和顶栏角标对不上"的割裂。</p>
 *
 * <p>WebSocket 实例放在模块作用域而不是 state 里：它不需要响应式，
 * 放进 state 反而会被 Vue 的 Proxy 包装，调用 send 时有可能因 this 指向异常而失败。</p>
 *
 * <p><b>日志：</b>长连接的状态迁移是这类功能最难排查的部分 ——
 * "消息没收到"可能是没连上、可能是断了在退避重连、也可能是收到了但没渲染。
 * 因此连接的建立/关闭/重连、每一帧的收发都留了日志，遇到问题先看控制台
 * 就能把范围缩到某一环。</p>
 */

// ---------------- 模块级连接状态（不参与响应式） ----------------
let socket: WebSocket | null = null;
let heartbeatTimer: any = null;
let reconnectTimer: any = null;
/** 断线重连的退避时长：1s 起，每次翻倍，上限 15s */
let reconnectDelay = 1000;
/** 是不是"用户主动断开"（退出登录 / 离开站点），主动断开不触发重连 */
let manualClosed = true;
/** 重连次数，仅用于日志展示 */
let reconnectCount = 0;

const RECONNECT_MAX = 15000;
/** 心跳间隔：25 秒。低于常见的 30/60 秒代理空闲超时，避免被中间设备掐断 */
const HEARTBEAT_INTERVAL = 25000;

/**
 * 由 HTTP 基址推导 WebSocket 地址。
 *
 * <p>后端 context-path 是 /api，所以完整路径是 {@code /api/ws/chat}（漏掉 /api 会一直 404，
 * 表现为"连不上、不断重连"）；token 只能放查询串 —— 浏览器原生 WebSocket
 * 不允许自定义请求头，REST 那套 TOKEN 头在这里用不了。</p>
 */
function buildWsUrl(token: string) {
  const wsBase = BASE_URL
    ? BASE_URL.replace(/^http/, 'ws')
    : `${window.location.protocol === 'https:' ? 'wss:' : 'ws:'}//${window.location.host}`;
  return `${wsBase}/api/ws/chat?token=${encodeURIComponent(token)}`;
}

export const useChatStore = defineStore('chat', {
  state: () => ({
    /** 顶栏角标用的未读总数 */
    unreadTotal: 0,
    /** 长连接是否可用（不可用时发消息自动降级走 HTTP） */
    connected: false,
    /** 会话列表 */
    conversations: [] as any[],
    /** 当前打开的会话ID */
    activeId: '' as string,
    /** 当前会话的元信息（对方昵称、关联岗位等） */
    activeConversation: null as any,
    /** 当前会话的消息（按时间正序） */
    messages: [] as any[],
    /** 消息加载中 */
    loadingMessages: false,
  }),

  actions: {
    // ------------------------------------------------------------------
    // 长连接
    // ------------------------------------------------------------------

    /**
     * 建立长连接（幂等，可重复调用）。
     * 未登录时不连：握手会被服务端拒绝，白跑一次重连逻辑。
     */
    ensureConnected() {
      const token = localStorage.getItem(USER_TOKEN);
      if (!token) {
        log.debug('未登录，跳过建立长连接');
        return;
      }
      if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) {
        log.debug('长连接已存在（readyState=%s），跳过', socket.readyState);
        return;
      }
      manualClosed = false;

      const url = buildWsUrl(token);
      log.info('建立聊天长连接 %s', url.replace(/token=.*/, 'token=***'));
      try {
        socket = new WebSocket(url);
      } catch (e) {
        log.error('WebSocket 创建失败，发消息将降级走 HTTP', e);
        this.scheduleReconnect();
        return;
      }

      socket.onopen = () => {
        this.connected = true;
        reconnectCount = 0;
        log.info('聊天长连接已建立，开始心跳（%sms 一次）', HEARTBEAT_INTERVAL);
        // 连上之后再拉一次未读数，避免离线期间产生的未读没被计入
        this.refreshUnread();
        reconnectDelay = 1000;
        heartbeatTimer = setInterval(() => {
          this.sendFrame({type: 'ping'});
        }, HEARTBEAT_INTERVAL);
      };

      socket.onmessage = (event) => {
        this.dispatch(event.data);
      };

      socket.onclose = (event) => {
        this.connected = false;
        if (heartbeatTimer) {
          clearInterval(heartbeatTimer);
          heartbeatTimer = null;
        }
        socket = null;
        if (manualClosed) {
          log.info('聊天长连接已关闭（主动断开）');
        } else {
          log.warn('聊天长连接意外断开 code=%s reason=%s，将自动重连',
            event && event.code, (event && event.reason) || '无');
          this.scheduleReconnect();
        }
      };

      socket.onerror = () => {
        // 具体的失败原因在 onclose 里统一处理（重连/降级），这里不重复提示。
        // 但记一条日志：onerror 与 onclose 是成对的，只有 onerror 没有 onclose
        // 往往说明连接卡在握手中（例如 token 无效被服务端拒了）。
        log.warn('聊天长连接发生错误（若随后没有 onclose，通常是握手被拒）');
      };
    },

    /** 退避重连：失败一次等 1s，两次 2s，四次 8s，上限 15s */
    scheduleReconnect() {
      if (reconnectTimer || manualClosed) {
        return;
      }
      reconnectCount += 1;
      log.info('第 %s 次重连将在 %sms 后进行', reconnectCount, reconnectDelay);
      reconnectTimer = setTimeout(() => {
        reconnectTimer = null;
        reconnectDelay = Math.min(reconnectDelay * 2, RECONNECT_MAX);
        this.ensureConnected();
      }, reconnectDelay);
    },

    /** 主动断开（退出登录时调用），不再自动重连 */
    disconnect() {
      manualClosed = true;
      if (heartbeatTimer) {
        clearInterval(heartbeatTimer);
        heartbeatTimer = null;
      }
      if (reconnectTimer) {
        clearTimeout(reconnectTimer);
        reconnectTimer = null;
      }
      if (socket) {
        socket.close();
        socket = null;
      }
      this.connected = false;
      this.unreadTotal = 0;
      log.info('已主动断开聊天长连接');
    },

    /** 发送一帧 JSON；连接不可用时返回 false，由调用方决定是否降级 */
    sendFrame(payload: any): boolean {
      if (!socket || socket.readyState !== WebSocket.OPEN) {
        return false;
      }
      try {
        socket.send(JSON.stringify(payload));
        // ping/pong 是心跳，打出来只会刷屏，只在 debug 级别留痕
        if (payload && payload.type !== 'ping') {
          log.debug('→ WS 发送 type=%s', payload.type);
        }
        return true;
      } catch (e) {
        log.error('WS 发送失败 type=%s', payload && payload.type, e);
        return false;
      }
    },

    /** 处理服务端帧。协议见后端 ChatWebSocketHandler 的类注释 */
    dispatch(raw: string) {
      let msg: any;
      try {
        msg = JSON.parse(raw);
      } catch (e) {
        log.warn('收到无法解析的聊天帧：%s', String(raw).slice(0, 120));
        return;
      }
      if (msg.type !== 'pong') {
        log.debug('← WS 收到 type=%s', msg.type);
      }
      switch (msg.type) {
        case 'ready':
          this.unreadTotal = msg.unread || 0;
          log.info('聊天服务握手完成，当前未读 %s 条', this.unreadTotal);
          break;
        case 'pong':
          break;
        case 'unread':
          this.unreadTotal = msg.total || 0;
          break;
        case 'message':
          this.onIncomingMessage(msg);
          break;
        case 'read':
          // 对方读了我发的消息：刷新会话列表即可（列表里不展示"已读"标记，保持界面简洁）
          this.loadConversations();
          break;
        case 'error':
          log.warn('聊天服务返回错误：%s', msg.msg);
          break;
        default:
          log.debug('收到未处理的帧类型：%s', msg.type);
          break;
      }
    },

    /** 收到新消息：在聊天页就追加进气泡流，不在聊天页就刷新会话列表摘要 */
    onIncomingMessage(frame: any) {
      const data = frame.data;
      if (!data) {
        return;
      }
      if (frame.conversationId === this.activeId) {
        // 按 id 去重：自己发出去的消息服务端也会回推一份，多标签页场景可能收到重复帧
        if (!this.messages.some((m: any) => String(m.id) === String(data.id))) {
          this.messages.push(data);
        }
        // 正在看这个会话，收到对方的新消息即视为已读，避免角标一直挂着；
        // 自己发的消息回推不算"对方已读"，不用再回一帧 read。
        const myId = String(localStorage.getItem(USER_ID) || '');
        if (String(data.fromUserId) !== myId) {
          this.markRead(frame.conversationId);
        }
      }
      this.loadConversations();
    },

    // ------------------------------------------------------------------
    // 业务动作
    // ------------------------------------------------------------------

    async refreshUnread() {
      if (!localStorage.getItem(USER_TOKEN)) {
        return;
      }
      try {
        const res: any = await unreadApi({});
        this.unreadTotal = res.data || 0;
      } catch (e) {
        // 未读数拿不到不影响主流程，静默即可；但留一条 debug 便于排查"角标不对"
        log.debug('未读数获取失败（不影响主流程）', e);
      }
    },

    async loadConversations() {
      if (!localStorage.getItem(USER_TOKEN)) {
        return;
      }
      try {
        const res: any = await conversationsApi({});
        this.conversations = res.data || [];
      } catch (e) {
        this.conversations = [];
        log.warn('会话列表加载失败', e);
      }
    },

    /**
     * 打开与某人的会话，返回会话ID。
     * @param peerId  对方用户ID（求职者传 HR，HR 传求职者，由后端判定角色）
     * @param thingId 关联岗位ID，可不传
     */
    async openConversation(peerId: string, thingId?: string) {
      log.info('打开会话 peerId=%s thingId=%s', peerId, thingId || '-');
      const res: any = await openApi({peerId, thingId: thingId || ''});
      const conv = res.data;
      if (!conv) {
        log.warn('打开会话失败：后端未返回会话数据 peerId=%s', peerId);
        return '';
      }
      return String(conv.id);
    },

    async loadMessages(conversationId: string) {
      this.activeId = conversationId;
      this.loadingMessages = true;
      try {
        const res: any = await messagesApi({conversationId});
        const data = res.data || {};
        this.activeConversation = data.conversation || null;
        this.messages = data.messages || [];
        log.debug('会话 %s 加载了 %s 条消息', conversationId, this.messages.length);
      } catch (e) {
        this.messages = [];
        this.activeConversation = null;
        log.warn('会话 %s 消息加载失败', conversationId, e);
      } finally {
        this.loadingMessages = false;
      }
    },

    /**
     * 发消息。优先走 WebSocket（实时）；长连接不可用时降级到 HTTP 接口，
     * 消息一样会落库，只是没有实时推送 —— 这样"浏览器禁用了 WebSocket"
     * 或"公司代理不支持 Upgrade"时功能不会整体不可用。
     */
    async sendMessage(conversationId: string, content: string) {
      const text = (content || '').trim();
      if (!text) {
        return false;
      }
      if (this.sendFrame({type: 'send', conversationId, content: text})) {
        return true;
      }
      log.info('长连接不可用，消息降级走 HTTP 发送 conversationId=%s', conversationId);
      const res: any = await sendApi({conversationId, content: text});
      const msg = res.data;
      if (msg && !this.messages.some((m: any) => String(m.id) === String(msg.id))) {
        this.messages.push(msg);
      }
      return true;
    },

    /** 标记已读：优先走长连接，失败则退回 HTTP */
    async markRead(conversationId: string) {
      if (!conversationId) {
        return;
      }
      if (this.sendFrame({type: 'read', conversationId})) {
        return;
      }
      try {
        await readApi({conversationId});
      } catch (e) {
        // 忽略：下次打开会话会再标一次
        log.debug('标记已读失败（下次打开会话会重试）', e);
      }
    },
  },
});
