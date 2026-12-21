package com.gk.study.config;

import com.gk.study.interceptor.AccessInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class MyConfig implements WebMvcConfigurer {

    @Value("${File.uploadPath}")
    private String uploadPath;

    /**
     * 用 Spring 容器里的拦截器 Bean，而不是 new 一个。
     * 这样 @Value / @Autowired 才会生效（鉴权开关 app.auth.enabled 依赖此点）。
     */
    @Autowired
    private AccessInterceptor accessInterceptor;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 说明：本项目用「请求头里的 token」做认证，不依赖 Cookie，
        // 因此不存在 CSRF 里"跨站自动携带凭据"的问题。
        // 生产环境建议把 allowedOriginPatterns 收窄为实际前端域名，
        // 例如 .allowedOriginPatterns("https://job.example.com")；
        // 现在的 "*" 是为了方便用 127.0.0.1 / 局域网 IP / 手机浏览器随时联调。
        registry.addMapping("/**")//项目中的所有接口都支持跨域
                .allowedOriginPatterns("*") //所有地址都可以访问，也可以配置具体地址
                .allowCredentials(true)
                .allowedMethods("*")//"GET", "HEAD", "POST", "PUT", "DELETE", "OPTIONS"
                .maxAge(3600); // 预检结果缓存 1 小时，减少 OPTIONS 请求
    }


    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {

        // 添加swagger静态资源
        registry.addResourceHandler("doc.html").addResourceLocations("classpath:/META-INF/resources/");
        registry.addResourceHandler("/webjars/**").addResourceLocations("classpath:/META-INF/resources/webjars/");

        // 只公开图片目录。简历附件目录不加入静态映射，必须通过 /resume/download
        // 接口并经过本人 / 投递关系 / 管理员权限校验后才能读取。
        String location = "file:" + uploadPath.replace("\\", "/");
        if (!location.endsWith("/")) {
            location += "/";
        }
        registry.addResourceHandler("/staticfiles/image/**")
                .addResourceLocations(location + "image/");
        registry.addResourceHandler("/staticfiles/avatar/**")
                .addResourceLocations(location + "avatar/");
        registry.addResourceHandler("/staticfiles/company/**")
                .addResourceLocations(location + "company/");
        registry.addResourceHandler("/staticfiles/resume-cover/**")
                .addResourceLocations(location + "resume-cover/");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 自定义拦截器：接口验权 + 操作日志
        // 静态资源与接口文档不经过拦截器，省掉每个图片请求的判断开销。
        registry.addInterceptor(accessInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/staticfiles/**", "/doc.html", "/webjars/**", "/v3/api-docs/**");
    }
}
