import { UserConfig, ConfigEnv } from 'vite';
import { createVitePlugins } from './build/vite/plugins';
import { resolve } from 'path';
import { VITE_PORT } from './build/constant';

function pathResolve(dir: string) {
  return resolve(process.cwd(), '.', dir);
}

// https://vitejs.dev/config/
export default ({ command }: ConfigEnv): UserConfig => {
  const isBuild = command === 'build';
  let base: string;
  if (command === 'build') {
    base = '/';
  } else {
    base = '/';
  }
  return {
    base,
    publicDir: "public", //静态资源服务的文件夹
    resolve: {
      alias: [
        {
          find: 'vue-i18n',
          replacement: 'vue-i18n/dist/vue-i18n.cjs.js',
        },
        // 别名 /@/xxxx => src/xxxx
        {
          find: '/@',
          replacement: pathResolve('src') + '/',
        },
      ],
    },
    // plugins
    plugins: createVitePlugins(isBuild),

    // 预构建依赖（开发服务器）
    // 显式声明项目里用到的第三方库，让 Vite 在启动时一次性预打包。
    // 不声明的话，Vite 会在页面首次用到某个库时才去发现并优化它，
    // 然后刷新整个页面（控制台打印 "new dependencies optimized"）——
    // 这就是"每打开一个新页面都要卡一下、页面还会自己闪一下"的常见原因。
    optimizeDeps: {
      include: [
        'vue',
        'vue-router',
        'pinia',
        'pinia-plugin-persistedstate',
        'axios',
        'qs',
        '@vueuse/core',
        '@vueuse/components',
        'ant-design-vue',
        '@ant-design/icons-vue',
        'echarts',
      ],
    },

    // css
    css: {},

    // 生产构建
    build: {
      // antd 单文件较大，调高体积告警阈值避免刷屏
      chunkSizeWarningLimit: 1500,
      rollupOptions: {
        output: {
          // 把体积大、变动少的第三方库单独分包：
          // 业务代码每次改动只会让业务分包 hash 变化，vue/antd/echarts 这些
          // 体积最大的库仍命中浏览器缓存，二次访问基本不重复下载。
          manualChunks: {
            'vue-vendor': ['vue', 'vue-router', 'pinia', 'pinia-plugin-persistedstate'],
            'antd-vendor': ['ant-design-vue', '@ant-design/icons-vue'],
            'echarts-vendor': ['echarts'],
          },
        },
      },
    },

    // server
    server: {
      hmr: { overlay: false }, // 禁用或配置 HMR 连接 设置 server.hmr.overlay 为 false 可以禁用服务器错误遮罩层
      // 服务配置
      port: VITE_PORT, // 类型： number 指定服务器端口;
      open: false, // 类型： boolean | string在服务器启动时自动在浏览器中打开应用程序；
      cors: true, // 类型： boolean | CorsOptions 为开发服务器配置 CORS。默认启用并允许任何源
      host: '0.0.0.0', // IP配置，支持从IP启动
      https: false, // 禁用https
      // proxy,
    },
  };
};
