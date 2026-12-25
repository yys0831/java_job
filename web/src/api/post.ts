// 权限问题后期增加
import { get, post } from '/@/utils/http/axios';
import { UserState } from '/@/store/modules/user/types';
// import axios from 'axios';
enum URL {
    listUserPostUrl = '/api/post/listUserPostApi',
    listCompanyPostUrl = '/api/post/listCompanyPostApi',
    create = '/api/post/create',
    interviewInfo = '/api/post/interviewInfo',
    inviteInterview = '/api/post/inviteInterview',
    respondInterview = '/api/post/respondInterview',
    notifyInterviewResult = '/api/post/notifyInterviewResult',
}

const listUserPostApi = async (params: any) => get<any>({ url: URL.listUserPostUrl, params: params, data: {}, headers: {} });
const listCompanyPostApi = async (params: any) => get<any>({ url: URL.listCompanyPostUrl, params: params, data: {}, headers: {} });
const createApi = async (data: any) =>
    post<any>({ url: URL.create, params: {}, data: data, headers: { 'Content-Type': 'multipart/form-data;charset=utf-8' } });
/** 查询会话关联的投递记录（含面试状态与安排） */
const getInterviewInfoApi = async (params: any) =>
    get<any>({ url: URL.interviewInfo, params: params, data: {}, headers: {} });
/** HR 发送面试邀请 */
const inviteInterviewApi = async (params: any) =>
    post<any>({ url: URL.inviteInterview, params: params, headers: {} });
/** 求职者接受 / 拒绝面试邀请：accept 取 1 / 0 */
const respondInterviewApi = async (params: any) =>
    post<any>({ url: URL.respondInterview, params: params, headers: {} });
/** 面试结果通知：result 取 PASS / FAIL */
const notifyInterviewResultApi = async (params: any) =>
    post<any>({ url: URL.notifyInterviewResult, params: params, headers: {} });

export {
    listUserPostApi,
    listCompanyPostApi,
    createApi,
    getInterviewInfoApi,
    inviteInterviewApi,
    respondInterviewApi,
    notifyInterviewResultApi,
};
