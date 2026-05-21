package com.bupt.charging.config;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.hibernate.proxy.HibernateProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

/**
 * Jackson 全局配置
 * - 处理 Hibernate 懒加载代理
 * - 支持 Java 8 时间类型
 */
@Configuration
public class JacksonConfig {

    @Bean
    public ObjectMapper objectMapper(Jackson2ObjectMapperBuilder builder) {
        ObjectMapper mapper = builder
                .modules(new JavaTimeModule())
                .failOnUnknownProperties(false)
                .build();
        // 防止空 bean 序列化报错
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
        // 全局忽略 Hibernate proxy 产生的 hibernateLazyInitializer / handler 属性
        mapper.addMixIn(HibernateProxy.class, HibernateProxyMixin.class);
        return mapper;
    }

    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private abstract static class HibernateProxyMixin {}
}
