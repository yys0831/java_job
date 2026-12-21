// 岗位智能推荐相关接口
import { get } from '/@/utils/http/axios';

enum URL {
    list = '/api/recommend/list',
    similar = '/api/recommend/similar',
    hot = '/api/recommend/hot',
}

// 个性化推荐（userId 与 token 至少传一个，都不传则返回冷启动结果）
const recommendApi = async (params: any) => get<any>({url: URL.list, params: params, data: {}, headers: {}});

// 相似职位
const similarApi = async (params: any) => get<any>({url: URL.similar, params: params, data: {}, headers: {}});

// 热门职位
const hotApi = async (params: any) => get<any>({url: URL.hot, params: params, data: {}, headers: {}});

export {recommendApi, similarApi, hotApi};
