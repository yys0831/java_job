package com.gk.study.config;

import com.github.xiaoymin.knife4j.spring.annotations.EnableKnife4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import springfox.documentation.builders.ApiInfoBuilder;
import springfox.documentation.builders.PathSelectors;
import springfox.documentation.builders.RequestHandlerSelectors;
import springfox.documentation.oas.annotations.EnableOpenApi;
import springfox.documentation.service.ApiInfo;
import springfox.documentation.spi.DocumentationType;
import springfox.documentation.spring.web.plugins.Docket;

/**
 * 接口文档（Knife4j / OpenAPI 3）。
 *
 * <p>加了 {@code @ConditionalOnProperty} 开关：接口文档会把全部接口路径、参数结构、
 * 示例数据暴露出来，是攻击者做信息收集的现成地图，因此<b>生产环境应当关闭</b>。
 * 只需把 application.yml 里的 {@code app.swagger.enabled} 改成 false，
 * 整个文档相关 Bean 都不会装配，{@code /api/doc.html} 直接 404。</p>
 */
@EnableKnife4j
@Configuration
@EnableOpenApi
@ConditionalOnProperty(name = "app.swagger.enabled", havingValue = "true", matchIfMissing = true)
public class Swagger3Config {

    @Bean
    public Docket coreApiConfig() {
        return new Docket(DocumentationType.OAS_30)
                .apiInfo(getApiInfo())
                .groupName("apis")
                .select()
                .apis(RequestHandlerSelectors.basePackage("com.gk.study.controller"))
                .paths(PathSelectors.any())
                .build();
    }

    private ApiInfo getApiInfo() {
        return new ApiInfoBuilder()
                .title("岗位智能推荐求职招聘系统 接口文档")
                .description("包含岗位检索、个性化推荐、简历投递、收藏心愿、用户与权限管理等模块的接口说明")
                .version("2.0")
                .build();
    }
}
