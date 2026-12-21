<template>
  <div class="content-list">
    <div class="list-title">我的收藏</div>
    <div role="tablist" class="list-tabs-view flex-view">
    </div>
    <div class="list-content">
      <div class="collect-thing-view">
        <div class="thing-list flex-view">
          <div class="sub-li" v-for="item in pageData.collectData" :key="item.id" @click="handleClickItem(item)">
            <a class="job-info" target="_blank">
              <div class="sub-li-top">
                <div class="sub-li-info">
                  <p class="name">{{item.title}}</p>
                </div>
                <p class="salary">{{item.salary}}</p>
              </div>
              <p class="job-text">
                <span>{{item.location}}</span>
                <span>{{item.workExpe}}</span>
                <span>{{item.education}}</span>
              </p>
            </a>
            <button type="button" class="remove-btn" @click.stop="handleRemove(item)">取消收藏</button>
          </div>

          <!--          <div class="thing-item item-column-3" v-for="(item,index) in pageData.collectData" :key="index">-->
<!--            <div class="remove" @click="handleRemove(item)">移出</div>-->
<!--            <div class="img-view" @click="handleClickItem(item)">-->
<!--              <img :src="item.cover">-->
<!--            </div>-->
<!--            <div class="info-view">-->
<!--              <h3 class="thing-name">{{item.title}}</h3>-->
<!--              <p class="authors" v-if="item.author">{{item.author}}（作者)</p>-->
<!--              <p class="translators" v-if="item.translator">{{item.translator}}（译者）</p>-->
<!--            </div>-->
<!--          </div>-->
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import {createLogger} from '/@/utils/logger';
const log = createLogger('index:user:collect-thing-view');

import {message} from 'ant-design-vue';
import {userCollectListApi, unCollectApi} from '/@/api/thingCollect'
import {BASE_URL} from "/@/store/constants";
import {useUserStore} from "/@/store";

const router = useRouter();
const userStore = useUserStore();

const pageData = reactive({
  collectData: []
})

onMounted(()=>{
  getCollectThingList()
})

const handleClickItem =(record) =>{
  // 路由内跳转，避免新标签整页重载
  router.push({name: 'detail', query: {id: record.thingId}})
}
const handleRemove =(record)=> {
  unCollectApi({id: record.id}).then(res => {
    message.success(res.msg || '已取消收藏')
    getCollectThingList()
  }).catch(err => {
    log.warn('取消收藏失败', err)
    message.error(err?.msg || '取消失败，请稍后重试')
  })
}
const getCollectThingList =()=> {
  let userId = userStore.user_id
  userCollectListApi({userId: userId}).then(res => {
    res.data.forEach(item => {
      // 有图才拼地址；无图或选择"不显示图片"（哨兵值 none）时置空
      if (item.cover && item.cover !== 'none') {
        item.cover = BASE_URL + '/api/staticfiles/image/' + item.cover
      } else {
        item.cover = ''
      }
    })
    log.debug(res.data)
    pageData.collectData = res.data
  }).catch(err => {
    log.debug(err.msg)
  })
}

</script>
<style scoped lang="less">
.flex-view {
  display: -webkit-box;
  display: -ms-flexbox;
  display: flex;
}

.content-list {
  -webkit-box-flex: 1;
  -ms-flex: 1;
  flex: 1;

  .list-title {
    color: #152844;
    font-weight: 600;
    font-size: 18px;
    line-height: 24px;
    height: 24px;
    margin-bottom: 4px;
  }

  .list-tabs-view {
    position: relative;
    border-bottom: 1px solid #cedce4;
    height: 12px;
    line-height: 42px;
  }
}

.thing-list {
  -ms-flex-wrap: wrap;
  flex-wrap: wrap;
  -webkit-box-pack: start;
  -ms-flex-pack: start;
  justify-content: flex-start;
  gap: 24px;
  padding-top: 24px;

  .sub-li {
    position: relative;
    background-color: #f6fbfb;
    height: 120px;
    overflow: hidden;
    transition: all .2s linear;
    display: block;
    width: 250px;
    font-size: 0;
    padding: 16px 20px;
    box-sizing: border-box;
    .job-info {
      padding: 16px 20px;
      box-sizing: border-box;
    }
    .sub-li-top {
      margin-bottom: 12px;
      display: flex;
      width: 100%;
      align-items: center;
      .name {
        color: #222;
        font-size: 16px;
        font-weight: 500;
        line-height: 22px;
        transition: all .2s linear;
        position: relative;
        max-width: 200px;
        margin-right: 8px;
        overflow: hidden;
        text-overflow: ellipsis;
        white-space: nowrap;
      }
      .salary {
        font-size: 16px;
        font-weight: 500;
        color: #fe574a;
        line-height: 22px;
        flex: none;
      }
    }
    .sub-li-info {
      display: flex;
      align-items: center;
      flex-wrap: wrap;
      height: 22px;
      overflow: hidden;
      flex: 1;
    }
    .job-text {
      white-space: normal;
      padding-right: 0;
      height: 22px;
      line-height: 22px;
      overflow: hidden;
      word-break: break-all;
      max-width: none;
      span {
        display: inline-block;
        height: 18px;
        font-size: 13px;
        font-weight: 400;
        color: #666;
        line-height: 18px;
        padding-right: 20px;
        border-radius: 4px;
        background: #f8f8f8;
      }
    }
  }

  .remove-btn {
    position: absolute;
    right: 10px;
    bottom: 8px;
    padding: 2px 8px;
    border: 0;
    border-radius: 4px;
    background: #fff;
    color: #667085;
    font-size: 12px;
    cursor: pointer;
  }

  .remove-btn:hover {
    color: #e5484d;
  }

}
</style>
