package com.gaoshang.travelling_assistant.config;

import io.minio.MinioClient;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
// 自动读取 application.yml 中以 "minio" 开头的配置项
@ConfigurationProperties(prefix = "minio")
public class MinioConfig {
    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String bucketName;
    /**
     * 将 MinioClient 注册为 Spring 容器中的单例 Bean
     * 后续在 MinioUtils 中可以直接通过构造方法/字段注入使用，避免重复创建连接实例
     */
    @Bean
    public MinioClient minioClient() {
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }
}
