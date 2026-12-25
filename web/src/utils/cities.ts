// 城市选项数据：value 为城市名（与岗位 location、简历 expectCity 保持一致）
// pinyin 用于输入拼音或首字母快速搜索
interface CityItem {
  value: string
  label: string
  province: string
  pinyin: string
}

const CITY_GROUPS: Record<string, string[]> = {
  '直辖市': ['北京:beijing bj', '上海:shanghai sh', '天津:tianjin tj', '重庆:chongqing cq'],
  '广东': ['广州:guangzhou gz', '深圳:shenzhen sz', '珠海:zhuhai zh', '佛山:foshan fs', '东莞:dongguan dg', '中山:zhongshan zs', '惠州:huizhou hz', '汕头:shantou st', '湛江:zhanjiang zj'],
  '浙江': ['杭州:hangzhou hz', '宁波:ningbo nb', '温州:wenzhou wz', '嘉兴:jiaxing jx', '绍兴:shaoxing sx', '金华:jinhua jh', '台州:taizhou tz'],
  '江苏': ['南京:nanjing nj', '苏州:suzhou sz', '无锡:wuxi wx', '常州:changzhou cz', '南通:nantong nt', '扬州:yangzhou yz', '徐州:xuzhou xz'],
  '福建': ['福州:fuzhou fz', '厦门:xiamen xm', '泉州:quanzhou qz', '漳州:zhangzhou zz', '莆田:putian pt', '宁德:ningde nd', '龙岩:longyan ly', '三明:sanming sm', '南平:nanping np'],
  '四川': ['成都:chengdu cd', '绵阳:mianyang my', '德阳:deyang dy', '宜宾:yibin yb'],
  '湖北': ['武汉:wuhan wh', '宜昌:yichang yc', '襄阳:xiangyang xy'],
  '湖南': ['长沙:changsha cs', '株洲:zhuzhou zz', '湘潭:xiangtan xt'],
  '河南': ['郑州:zhengzhou zz', '洛阳:luoyang ly', '开封:kaifeng kf'],
  '山东': ['济南:jinan jn', '青岛:qingdao qd', '烟台:yantai yt', '潍坊:weifang wf', '临沂:linyi ly'],
  '河北': ['石家庄:shijiazhuang sjz', '唐山:tangshan ts', '保定:baoding bd'],
  '山西': ['太原:taiyuan ty'],
  '陕西': ['西安:xian xa', '咸阳:xianyang xy'],
  '辽宁': ['沈阳:shenyang sy', '大连:dalian dl', '鞍山:anshan as'],
  '吉林': ['长春:changchun cc', '吉林:jilin jl'],
  '黑龙江': ['哈尔滨:harbin heb', '齐齐哈尔:qiqihar qqhe'],
  '安徽': ['合肥:hefei hf', '芜湖:wuhu wh', '蚌埠:bengbu bb'],
  '江西': ['南昌:nanchang nc', '赣州:ganzhou gz', '九江:jiujiang jj'],
  '广西': ['南宁:nanning nn', '桂林:guilin gl', '柳州:liuzhou lz'],
  '海南': ['海口:haikou hk', '三亚:sanya sy'],
  '贵州': ['贵阳:guiyang gy', '遵义:zunyi zy'],
  '云南': ['昆明:kunming km', '大理:dali dl'],
  '西藏': ['拉萨:lasa ls'],
  '甘肃': ['兰州:lanzhou lz'],
  '青海': ['西宁:xining xn'],
  '宁夏': ['银川:yinchuan yc'],
  '新疆': ['乌鲁木齐:wulumuqi wlmq'],
  '内蒙古': ['呼和浩特:huhehaote hhht', '包头:baotou bt'],
  '港澳台': ['香港:xianggang xg', '澳门:aomen am', '台北:taibei tb'],
}

export const CITY_OPTIONS: CityItem[] = Object.entries(CITY_GROUPS).flatMap(([province, list]) =>
  list.map(item => {
    const [value, pinyin] = item.split(':')
    return { value, label: value, province, pinyin: `${pinyin} ${value}` }
  })
)

/** 支持按城市名、省份、拼音全拼或首字母过滤 */
export const filterCity = (input: string, option: any) => {
  const keyword = (input || '').trim().toLowerCase()
  if (!keyword) {
    return true
  }
  const city = String(option?.value || '').toLowerCase()
  const province = String(option?.province || '').toLowerCase()
  const pinyin = String(option?.pinyin || '').toLowerCase()
  return city.includes(keyword) || province.includes(keyword) || pinyin.includes(keyword)
}
