// 权限问题后期增加
import { get, post } from '/@/utils/http/axios';
import { BASE_URL, USER_TOKEN, ADMIN_USER_TOKEN } from '/@/store/constants';
import { UserState } from '/@/store/modules/user/types';
// import axios from 'axios';
enum URL {
    list = '/api/resume/list',
    talentList = '/api/resume/talent/list',
    detail = '/api/resume/detail',
    view = '/api/resume/view',
    download = '/api/resume/download',
    deleteAttachment = '/api/resume/attachment/delete',
    create = '/api/resume/create',
    update = '/api/resume/update',
    delete = '/api/resume/delete',
}

const detailApi = async (params: any) => get<any>({ url: URL.detail, params: params, data: {}, headers: {} });
// 招聘方人才库：查询所有求职者的在线简历摘要（仅 HR / 管理员可用）
const talentListApi = async (params: any = {}) => get<any>({ url: URL.talentList, params: params, data: {}, headers: {} });
// 查看在线简历（招聘方可浏览所有求职者的在线简历，附件简历不会返回）
const viewApi = async (params: any) => get<any>({ url: URL.view, params: params, data: {}, headers: {} });

/**
 * 使用登录凭证下载简历附件。附件接口返回文件流，不能走统一的 JSON 响应拦截器，
 * 所以这里用 fetch 单独处理，并把后端返回的业务错误转换成可提示的对象。
 */
const downloadAttachmentApi = async (resumeId: string | number, attachmentId?: string | number, conversationId?: string | number) => {
    const query = encodeURIComponent(String(resumeId || ''));
    const attachmentQuery = attachmentId === undefined || attachmentId === null
        ? '' : `&attachmentId=${encodeURIComponent(String(attachmentId))}`;
    const conversationQuery = conversationId === undefined || conversationId === null
        ? '' : `&conversationId=${encodeURIComponent(String(conversationId))}`;
    // 与 axios 保持一致：后台页面只带 ADMINTOKEN，前台页面只带 TOKEN
    const isAdminPage = window.location.pathname.startsWith('/admin')
        || window.location.hash.startsWith('#/admin');
    const response = await fetch(`${BASE_URL}${URL.download}?resumeId=${query}${attachmentQuery}${conversationQuery}`, {
        method: 'GET',
        headers: {
            TOKEN: isAdminPage ? '' : (localStorage.getItem(USER_TOKEN) || ''),
            ADMINTOKEN: isAdminPage ? (localStorage.getItem(ADMIN_USER_TOKEN) || '') : '',
        },
    });
    const contentType = response.headers.get('content-type') || '';
    if (!response.ok || contentType.toLowerCase().includes('application/json')) {
        let body: any = null;
        try {
            body = await response.json();
        } catch (e) {
            // 非 JSON 错误响应保持下面的通用提示。
        }
        throw body || { msg: '简历附件下载失败' };
    }
    return {
        blob: await response.blob(),
        fileName: getFileName(response.headers.get('content-disposition')),
    };
};

const deleteAttachmentApi = async (resumeId: string | number, attachmentId: string | number) =>
    post<any>({ url: URL.deleteAttachment, params: { resumeId, attachmentId }, data: {}, headers: {} });

const getFileName = (contentDisposition: string | null) => {
    if (!contentDisposition) {
        return 'resume-attachment';
    }
    const encoded = contentDisposition.match(/filename\*=UTF-8''([^;]+)/i);
    if (encoded && encoded[1]) {
        return decodeURIComponent(encoded[1].replace(/["']/g, ''));
    }
    const normal = contentDisposition.match(/filename="?([^";]+)"?/i);
    return normal && normal[1] ? normal[1] : 'resume-attachment';
};

const listApi = async (params: any) => get<any>({ url: URL.list, params: params, data: {}, headers: {} });
const createApi = async (data: any) =>
    // FormData 的 Content-Type 必须让浏览器/axios 自动生成，里面要包含 boundary。
    // 手动写死 multipart/form-data 会导致 Spring 收不到 rawFile 文件字段。
    post<any>({ url: URL.create, params: {}, data: data, headers: {} });
const updateApi = async (data: any) =>
    post<any>({ url: URL.update, params: {}, data: data, headers: {} });
const deleteApi = async (params: any) => post<any>({ url: URL.delete, params: params, headers: {} });

export { listApi, talentListApi, createApi, updateApi, deleteApi , detailApi, viewApi, downloadAttachmentApi, deleteAttachmentApi };
