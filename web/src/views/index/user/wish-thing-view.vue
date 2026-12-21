<template>
  <div class="content-list">
    <div class="list-title">我的心愿单</div>
    <div role="tablist" class="list-tabs-view flex-view">
    </div>
    <div class="list-content">
      <div class="collect-thing-view">
        <div class="thing-list flex-view">
          <div class="sub-li" v-for="item in wishData" :key="item.id" @click="handleClickItem(item)">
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
            <button type="button" class="remove-btn" @click.stop="handleRemove(item)">移出心愿单</button>
          </div>

        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import {createLogger} from '/@/utils/logger';
const log = createLogger('index:user:wish-thing-view');

import {message} from 'ant-design-vue';
import {userWishListApi, unWishApi} from '/@/api/thingWish'
import {BASE_URL} from "/@/store/constants";
import {useUserStore} from "/@/store";

const router = useRouter();
const route = useRoute();
const userStore = useUserStore();

let wishData = ref([])

onMounted(()=>{
  getWishThingList()
})

const handleClickItem =(record)=> {
  // 路由内跳转，避免新标签整页重载
  router.push({name: 'detail', query: {id: record.thingId}})
}

const handleRemove =(record)=> {
  unWishApi({id:record.id}).then(res => {
    message.success(res.msg || '已从心愿单移除')
    getWishThingList()
  }).catch(err => {
    log.warn('移除心愿单失败', err)
    message.error(err?.msg || '移除失败，请稍后重试')
  })
}
const getWishThingList =()=> {
  let userId = userStore.user_id
  userWishListApi({userId: userId}).then(res => {
    res.data.forEach(item => {
      // 有图才拼地址；无图或选择"不显示图片"（哨兵值 none）时置空
      if (item.cover && item.cover !== 'none') {
        item.cover = BASE_URL + '/api/staticfiles/image/' + item.cover
      } else {
        item.cover = ''
      }
    })
    wishData.value = res.data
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
  padding-top: 24px;
  gap: 24px;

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
