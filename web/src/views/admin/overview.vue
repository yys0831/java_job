<template>

  <a-spin :spinning="showSpin">
    <div class="main">
      <a-card title="最近一周访问量">
        <div style="height: 300px;" ref="visitChartDiv"></div>
      </a-card>

      <a-row :gutter="[20,20]">
        <a-col :sm="24" :md="24" :lg="12">
          <a-card title="热门岗位排名" style="flex:1;">
            <div style="height: 300px;" ref="barChartDiv"></div>
          </a-card>
        </a-col>
        <a-col :sm="24" :md="24" :lg="12">
          <a-card title="热门分类比例" style="flex:1;">
            <div style="height: 300px;" ref="pieChartDiv"></div>
          </a-card>
        </a-col>
      </a-row>

    </div>
  </a-spin>

</template>

<script setup lang="ts">
import {createLogger} from '/@/utils/logger';
const log = createLogger('admin:overview');

import {ref} from 'vue';

import { InteractionOutlined, StarFilled, StarTwoTone } from '@ant-design/icons-vue';
// echarts 改为本地依赖。原先依赖 index.html 里从 CDN 加载的全局 echarts
// （<script src="https://cdn.staticfile.org/echarts/4.3.0/echarts.min.js">），
// 那是个约 1MB 的同步脚本，会阻塞所有页面的 HTML 解析；且 CDN 不通时后台概览页图表直接画不出来。
// 改为 import 后，Vite 会把它拆成独立 chunk，只有进入本页面才会加载。
import * as echarts from 'echarts';
import {listApi} from '/@/api/overview'

let showSpin = ref(true)

const visitChartDiv = ref()
const barChartDiv = ref()
const pieChartDiv = ref()

let visitChart, barChart, pieChart;

let tdata = reactive({
  data: {}
})

onMounted(() => {
  list()
  window.onresize = function () { // resize
    // 接口失败时图表不会被初始化，这里必须判空，否则 resize 会抛 TypeError
    visitChart && visitChart.resize()
    barChart && barChart.resize()
    pieChart && pieChart.resize()
  }
})

const list = () => {
  listApi({}).then(res => {
    log.debug(res.data)
    tdata.data = res.data
    initCharts()
    initBarChart()
    initPieChart()

    showSpin.value = false
  }).catch(err => {
    showSpin.value = false
  })
}

const initCharts = () => {
  let xData = []
  let uvData = []
  let pvData = []
  tdata.data.visitList.forEach((item, index) => {
    xData.push(item.day)
    uvData.push(item.uv)
    pvData.push(item.pv)
  })
  echarts.init(visitChartDiv.value)
  visitChart = echarts.init(visitChartDiv.value)
  let option = {
    title: {
      text: ''
    },
    tooltip: {
      trigger: 'axis'
    },
    legend: {
      data: ['独立IP(UV)', '接口请求量(PV)'],
      top: '90%',
      left: 'center'
    },
    grid: {
      top: '30px',
      left: '20px',
      right: '20px',
      bottom: '40px',
      containLabel: true
    },
    xAxis: {
      type: 'category',
      axisLabel: {
        textStyle: {
          color: '#2F4F4F'
        }
      },
      axisLine: {
        lineStyle: {
          color: '#2F4F4F'
        }
      },
      // boundaryGap: false,
      data: xData
    },
    yAxis: {
      type: 'value',
      axisLine: {show: false},
      axisTick: {show: false},
      splitLine: {
        show: true, // 网格线
        lineStyle: {
          color: 'rgba(10, 10, 10, 0.1)',
          width: 1,
          type: 'solid'
        }
      }
    },
    series: [
      {
        name: '独立IP(UV)',
        type: 'line',
        data: uvData
      },
      {
        name: '接口请求量(PV)',
        type: 'line',
        data: pvData
      }
    ]
  }
  visitChart.setOption(option)
}

const initBarChart = () => {
  let xData = []
  let yData = []
  tdata.data.popularThings.forEach((item, index) => {
    xData.push(item.title)
    yData.push(item.count)
  })
  // const xData = ['遥远的救世主', '平凡的世界', '测试书籍12', '测试书籍13', '测试书籍14', '测试书籍15', '测试书籍16', '测试书籍17']
  // const yData = [220, 200, 180, 150, 130, 110, 100, 80]
  barChart = echarts.init(barChartDiv.value)
  let option = {
    grid: {
      // containLabel 保证坐标轴标签不会被容器裁掉
      top: '50px',
      left: '20px',
      right: '20px',
      bottom: '10px',
      containLabel: true
    },
    title: {
      text: '热门岗位排名',
      textStyle: {
        color: '#aaa',
        fontStyle: 'normal',
        fontWeight: 'normal',
        fontSize: 18
      },
      x: 'center',
      y: 'top'
    },
    tooltip: {
      trigger: 'axis',
      axisPointer: {
        type: 'shadow'
      }
    },
    xAxis: {
      data: xData,
      type: 'category',
      axisLabel: {
        rotate: 30, // 倾斜30度
        interval: 0,
        margin: 12,
        // 岗位名称过长时省略显示，完整名称在 tooltip 中查看
        formatter: (value) => (value && value.length > 6 ? value.slice(0, 6) + '…' : value),
        textStyle: {
          color: '#2F4F4F'
        }
      },
      axisLine: {
        lineStyle: {
          color: '#2F4F4F'
        }
      }
    },
    yAxis: {
      type: 'value',
      axisLine: {show: false},
      axisTick: {show: false},
      splitLine: {
        show: true, // 网格线
        lineStyle: {
          color: 'rgba(10, 10, 10, 0.1)',
          width: 1,
          type: 'solid'
        }
      }
    },
    series: [
      {
        data: yData,
        type: 'bar',
        itemStyle: {
          normal: {
            color: function (params) {
              // 柱图颜色
              return '#70B0EA'
            }
          }
        }
      }
    ]
  }
  barChart.setOption(option)
}

const initPieChart = () => {
  let pieData = []
  tdata.data.popularClassification.forEach((item, index) => {
    pieData.push({name: item.title, value: item.count})
  })
  pieChart = echarts.init(pieChartDiv.value)
  const option = {
    grid: {
      // 让图表占满容器
      top: '40px',
      left: '40px',
      right: '40px',
      bottom: '40px'
    },
    title: {
      text: '热门岗位分类',
      textStyle: {
        color: '#aaa',
        fontStyle: 'normal',
        fontWeight: 'normal',
        fontSize: 18
      },
      x: 'center',
      y: 'top'
    },
    tooltip: {
      trigger: 'item'
    },
    legend: {
      type: 'scroll',
      bottom: 0,
      left: 'center'
    },
    series: [
      {
        name: '分类',
        type: 'pie',
        center: ['50%', '44%'],
        itemStyle: {
          normal: {
            color: function (params) {
              const colorList = ['#70B0EA', '#B3A3DA', '#88DEE2', '#62C4C8', '#58A3A1',
                '#F2B880', '#E58E8E', '#9BCB8C', '#8FA8E8', '#D9A7E0', '#7FC8D8']
              let index = params.dataIndex
              if (params.dataIndex >= colorList.length) {
                index = params.dataIndex % colorList.length
              }
              return colorList[index]
            }
          }
        },
        radius: ['38%', '64%'],
        avoidLabelOverlap: false,
        label: {
          show: false,
          position: 'center'
        },
        emphasis: {
          label: {
            show: true,
            fontSize: 20,
            fontWeight: 'bold'
          }
        },
        labelLine: {
          show: false
        },
        data: pieData
      }
    ]
  }
  pieChart.setOption(option)
}


</script>

<style lang="less" scoped>

.main {
  height: 100%;
  display: flex;
  gap: 20px;
  flex-direction: column;

  .box {
    padding: 12px;
    display: flex;
    flex-direction: column;

    .box-top {
      display: flex;
      flex-direction: row;
      align-items: center;
    }

    .box-value {
      color: #000000;
      font-size: 32px;
      margin-right: 12px;

      .v-e {
        font-size: 14px;
      }
    }

    .box-bottom {
      margin-top: 24px;
      color: #000000d9;
    }
  }
}

</style>
