import {get, post} from '/@/utils/http/axios';

/**
 * 聊天常用语接口：每个登录用户维护自己的快捷话术。
 */
enum URL {
    list = '/api/quickReply/list',
    create = '/api/quickReply/create',
    delete = '/api/quickReply/delete',
}

/** 我的常用语列表 */
const listQuickReplyApi = async (params: any = {}) =>
    get<any>({url: URL.list, params: params, data: {}, headers: {}});

/** 新增常用语 */
const createQuickReplyApi = async (params: any) =>
    post<any>({url: URL.create, params: params, headers: {}});

/** 删除常用语 */
const deleteQuickReplyApi = async (params: any) =>
    post<any>({url: URL.delete, params: params, headers: {}});

export {listQuickReplyApi, createQuickReplyApi, deleteQuickReplyApi};
