// 权限问题后期增加
import { get, post } from '/@/utils/http/axios';
import { UserState } from '/@/store/modules/user/types';
// import axios from 'axios';
enum URL {
    list = '/api/company/list',
    listUserCompany = '/api/company/listUserCompany',
    create = '/api/company/create',
    update = '/api/company/update',
}

const listApi = async (params?: any) => get<any>({ url: URL.list, params: params || {}, data: {}, headers: {} });
const listUserCompanyApi = async (params: any) => get<any>({ url: URL.listUserCompany, params: params, data: {}, headers: {} });
const createApi = async (data: any) =>
    post<any>({ url: URL.create, params: {}, data: data, headers: {} });
const updateApi = async (data: any) =>
    post<any>({ url: URL.update,params: {}, data: data, headers: {} });

export { listApi, listUserCompanyApi, createApi, updateApi };
