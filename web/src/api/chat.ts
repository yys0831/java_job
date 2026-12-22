import {get, post} from '/@/utils/http/axios';

/**
 * 站内聊天接口。
 *
 * 说明：写操作（open / send / read）用 POST，参数放在查询串里 —— 与项目里
 * thingCollect、wish 等既有接口保持一致（后端用 @RequestMapping 直接绑定普通参数，
 * 查询串和表单都能取到）。
 */
enum URL {
    conversations = '/api/chat/conversations',
    open = '/api/chat/open',
    messages = '/api/chat/messages',
    send = '/api/chat/send',
    read = '/api/chat/read',
    unread = '/api/chat/unread',
    shareResume = '/api/chat/share-resume',
}

/** 我的会话列表 */
const conversationsApi = async (params: any = {}) =>
    get<any>({url: URL.conversations, params: params, data: {}, headers: {}});

/** 打开（不存在则创建）与某人的会话 */
const openApi = async (params: any) =>
    post<any>({url: URL.open, params: params, headers: {}});

/** 拉取某会话的消息 + 会话本身 */
const messagesApi = async (params: any) =>
    get<any>({url: URL.messages, params: params, data: {}, headers: {}});

/** 发消息（WebSocket 不可用时的降级通道） */
const sendApi = async (params: any) =>
    post<any>({url: URL.send, params: params, headers: {}});

/** 求职者在会话中主动分享一份已上传的简历附件 */
const shareResumeAttachmentApi = async (params: any) =>
    post<any>({url: URL.shareResume, params: params, headers: {}});

/** 标记会话已读 */
const readApi = async (params: any) =>
    post<any>({url: URL.read, params: params, headers: {}});

/** 我的未读消息总数 */
const unreadApi = async (params: any = {}) =>
    get<any>({url: URL.unread, params: params, data: {}, headers: {}});

export {conversationsApi, openApi, messagesApi, sendApi, shareResumeAttachmentApi, readApi, unreadApi};
