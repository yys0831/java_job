<template>
  <div class="mine-infos-view">
    <div class="info-box flex-view">
      <img :src="avatarUrl" class="avatar-img" @error="handleAvatarLoadError">
      <div class="name-box">
        <h2 class="nick">{{ userStore.user_name }}</h2>
        <div class="age">
          <span>活跃1天</span>
          <span class="give-point"></span>
        </div>
      </div>
    </div>
    <div v-if="!isRecruiter" class="counts-view">
      <div class="counts flex-view">
        <div class="fans-box flex-item" @click="clickMenu('collectThingView')">
          <div class="text">收藏</div>
          <div class="num">{{collectCount}}</div>
        </div>
        <div class="split-line">
        </div>
        <div class="follow-box flex-item" @click="clickMenu('wishThingView')">
          <div class="text">心愿单</div>
          <div class="num">{{wishCount}}</div>
        </div>
<!--        <div class="split-line">-->
<!--        </div>-->
<!--        <div class="points-box flex-item">-->
<!--          <div class="text">积分</div>-->
<!--          <div class="num">0</div>-->
<!--        </div>-->
      </div>
    </div>
    <div v-if="isHr" class="order-box">
      <div class="title">招聘中心</div>
      <div class="list">
        <div class="mine-item flex-view" :class="{ active: route.name === 'hrWorkbench' }" @click="clickMenu('hrWorkbench')">
          <img :src="CommentIconImg">
          <span>招聘工作台</span>
        </div>
        <div class="mine-item flex-view" :class="{ active: route.name === 'companyPostView' }" @click="clickMenu('companyPostView')">
          <img :src="CommentIconImg">
          <span>投递管理</span>
        </div>
        <div class="mine-item flex-view" :class="{ active: route.name === 'myThingView' }" @click="clickMenu('myThingView')">
          <img :src="CommentIconImg">
          <span>岗位管理</span>
        </div>
        <div class="mine-item flex-view" :class="{ active: route.name === 'myCompanyView' }" @click="clickMenu('myCompanyView')">
          <img :src="CommentIconImg">
          <span>公司资料</span>
        </div>
      </div>
    </div>
    <div v-if="!isRecruiter" class="order-box">
      <div class="title">求职中心</div>
      <div class="list">
        <div class="mine-item flex-view" :class="{ active: route.name === 'myPostView' }" @click="clickMenu('myPostView')">
          <img :src="SettingIconImage" alt="编辑资料">
          <span>我的投递</span>
        </div>
        <div class="mine-item flex-view" :class="{ active: route.name === 'resumeEditView' }" @click="clickMenu('resumeEditView')">
          <img :src="SettingIconImage" alt="编辑资料">
          <span>我的简历</span>
        </div>
        <div class="mine-item flex-view" :class="{ active: route.name === 'commentView' }" @click="clickMenu('commentView')">
          <img :src="SettingIconImage">
          <span>我的评论</span>
        </div>
      </div>
    </div>
    <div class="setting-box">
      <div class="title">个人设置</div>
      <div class="list">
        <div class="mine-item flex-view" :class="{ active: route.name === 'userInfoEditView' }" @click="clickMenu('userInfoEditView')">
          <img :src="SettingIconImage" alt="编辑资料">
          <span>编辑资料</span>
        </div>
        <div class="mine-item flex-view" :class="{ active: route.name === 'securityView' }" @click="clickMenu('securityView')">
          <img :src="SafeIconImage" alt="账号安全">
          <span>账号安全</span>
        </div>
        <div class="mine-item flex-view" :class="{ active: route.name === 'pushView' }" @click="clickMenu('pushView')">
          <img :src="PushIconImage" alt="推送设置">
          <span>推送设置</span>
        </div>
        <div class="mine-item flex-view" :class="{ active: route.name === 'messageView' }" @click="clickMenu('messageView')">
          <img :src="MessageIconImage" alt="消息管理">
          <span>消息管理</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import {createLogger} from '/@/utils/logger';
const log = createLogger('index:user:mine-infos-view');

import AvatarImg from '/@/assets/images/avatar.jpg'
import MyOrderImg from '/@/assets/images/order-icon.svg'
import CommentIconImg from '/@/assets/images/order-thing-icon.svg'
import AddressIconImage from '/@/assets/images/order-address-icon.svg'
import PointIconImage from '/@/assets/images/order-point-icon.svg'
import SettingIconImage from '/@/assets/images/setting-icon.svg'
import SafeIconImage from '/@/assets/images/setting-safe-icon.svg'
import PushIconImage from '/@/assets/images/setting-push-icon.svg'
import MessageIconImage from '/@/assets/images/setting-msg-icon.svg'

import {userCollectListApi} from '/@/api/thingCollect'
import {userWishListApi} from '/@/api/thingWish'
import {detailApi as userDetailApi} from '/@/api/user'
import {BASE_URL, USER_ID} from '/@/store/constants'
import {useUserStore} from '/@/store';
const userStore = useUserStore();
const router = useRouter();
const route = useRoute();
// 仅企业 HR 显示招聘中心；已登录的 HR / 平台管理员不显示求职中心
const isHr = computed(() => String(userStore.user_role) === '2')
const isRecruiter = computed(() => ['2', '3'].includes(String(userStore.user_role)))


let collectCount = ref(0)
let wishCount = ref(0)
const avatarUrl = ref(AvatarImg)

onMounted(()=>{
  getCollectThingList()
  getWishThingList()
  loadAvatar()
  window.addEventListener('user-avatar-updated', handleUserAvatarUpdated)
})
onBeforeUnmount(() => {
  window.removeEventListener('user-avatar-updated', handleUserAvatarUpdated)
})

let avatarLoadVersion = 0
const loadAvatar = async () => {
  const currentLoad = ++avatarLoadVersion
  const userId = userStore.user_id || localStorage.getItem(USER_ID)
  if (!userId) return
  try {
    const user = await userDetailApi({userId})
    if (currentLoad !== avatarLoadVersion) return
    avatarUrl.value = user.data && user.data.avatar
      ? BASE_URL + '/api/staticfiles/avatar/' + user.data.avatar
      : AvatarImg
  } catch (err) {
    avatarUrl.value = AvatarImg
  }
}

const handleUserAvatarUpdated = (event) => {
  loadAvatar()
}

const handleAvatarLoadError = () => {
  avatarUrl.value = AvatarImg
}

const clickMenu =(name)=> {
  router.push({name: name})
}
const getCollectThingList =()=> {
  let userId = userStore.user_id
  userCollectListApi({userId: userId}).then(res => {
    collectCount.value = res.data.length
  }).catch(err => {
    log.debug(err.msg)
  })
}

const getWishThingList =()=> {
  let userId = userStore.user_id
  userWishListApi({userId: userId}).then(res => {
    wishCount.value = res.data.length
  }).catch(err => {
    log.debug(err.msg)
  })
}

</script>

<style scoped lang="less">
.flex-view {
  display: flex;
}

.mine-infos-view {
  width: 235px;
  margin-right: 0;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: #fff;
  box-shadow: var(--shadow-card);
  height: fit-content;
  overflow: hidden;

  .info-box {
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    padding: 16px 16px 0;
    overflow: hidden;
  }

  .avatar-img {
    width: 48px;
    height: 48px;
    margin-right: 16px;
    border-radius: 50%;
  }

  .name-box {
    -webkit-box-flex: 1;
    -ms-flex: 1;
    flex: 1;
    overflow: hidden;

    .nick {
      color: var(--text-1);
      font-weight: 600;
      font-size: 18px;
      line-height: 24px;
      height: 24px;
      text-overflow: ellipsis;
      white-space: nowrap;
      margin: 0;
      overflow: hidden;
    }

    .age {
      font-size: 12px;
      color: #6f6f6f;
      height: 16px;
      line-height: 16px;
      margin-top: 8px;
    }

    .give-point {
      color: #4684e2;
      cursor: pointer;
      float: right;
    }
  }

  .counts-view {
    border: none;
    padding: 16px;
  }

  .counts {
    margin-top: 12px;
    text-align: center;
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;

    .flex-item {
      -webkit-box-flex: 1;
      -ms-flex: 1;
      flex: 1;
      cursor: pointer;
    }

    .text {
      height: 16px;
      line-height: 16px;
      color: #6f6f6f;
    }

    .num {
      height: 18px;
      line-height: 18px;
      color: #152844;
      font-weight: 600;
      font-size: 14px;
      margin-top: 4px;
    }

    .split-line {
      width: 1px;
      height: 24px;
      background: #dae6f9;
    }
  }

  .intro-box {
    border-top: 1px solid var(--line);
    padding: 16px;

    .title {
      color: #6f6f6f;
      font-size: 12px;
      line-height: 16px;
    }

    .intro-content {
      color: #152844;
      font-size: 14px;
      line-height: 20px;
      overflow: hidden;
      text-overflow: ellipsis;
      margin: 8px 0;
    }
  }

  .create-box {
    cursor: pointer;
    border-top: 1px solid var(--line);
    padding: 16px;

    .title {
      position: relative;
      color: #152844;
      font-weight: 600;
      font-size: 14px;
      line-height: 18px;
      height: 18px;
    }

    .counts {
      margin-top: 12px;
      text-align: center;
      -webkit-box-align: center;
      -ms-flex-align: center;
      align-items: center;

      .flex-item {
        -webkit-box-flex: 1;
        -ms-flex: 1;
        flex: 1;
        cursor: pointer;
      }

      .split-line {
        width: 1px;
        height: 24px;
        background: #dae6f9;
      }
    }
  }

  .order-box {
    border-top: 1px solid #cedce4;
    padding: 16px;

    .title {
      color: #152844;
      font-weight: 600;
      font-size: 14px;
      line-height: 18px;
      height: 18px;
      margin-bottom: 8px;
    }

    .list {
      padding-left: 16px;

      .mine-item {
        border-top: 1px dashed var(--line);
        cursor: pointer;
        height: 48px;
        padding: 0 10px;
        margin-left: -10px;
        border-radius: 7px;
        transition: color .18s, background .18s;
        -webkit-box-align: center;
        -ms-flex-align: center;
        align-items: center;

        img {
          width: 24px;
          margin-right: 8px;
          height: 24px;
        }

        span {
          color: #152844;
          font-size: 14px;
        }

        &:hover, &.active {
          background: var(--brand-soft);

          span {
            color: var(--brand);
          }
        }
      }

      .mine-item:first-child {
        border: none;
      }
    }
  }

  .setting-box {
    border-top: 1px solid var(--line);
    padding: 16px;

    .title {
      color: #152844;
      font-weight: 600;
      font-size: 14px;
      line-height: 18px;
      height: 18px;
      margin-bottom: 8px;
    }

    .list {
      padding-left: 16px;
    }

    .mine-item {
      border-top: 1px dashed var(--line);
      cursor: pointer;
      height: 48px;
      padding: 0 10px;
      margin-left: -10px;
      border-radius: 7px;
      transition: color .18s, background .18s;
      -webkit-box-align: center;
      -ms-flex-align: center;
      align-items: center;

      img {
        width: 24px;
        margin-right: 8px;
        height: 24px;
      }

      span {
        color: #152844;
        font-size: 14px;
      }

      &:hover, &.active {
        background: var(--brand-soft);

        span {
          color: var(--brand);
        }
      }
    }

    .mine-item:first-child {
      border: none;
    }
  }
}
@media (max-width: 820px) {
  .mine-infos-view {
    width: 100%;
    margin-bottom: 16px;

    .order-box .list, .setting-box .list {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: 2px 8px;
      padding-left: 0;
    }

    .order-box .list .mine-item, .setting-box .mine-item {
      height: 42px;
      margin-left: 0;
      padding: 0 8px;
      border: 0;
    }
  }
}
</style>
