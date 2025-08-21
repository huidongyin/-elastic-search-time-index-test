package io.github.huidong.yin.elasticsearchtimeindextest;

import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.client.RestHighLevelClientBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@Configuration
@Slf4j
public class ElasticsearchConfig {

    @Value("${elasticsearch.endpoint}")
    private String endpoint;


    @Bean
    public RestHighLevelClient restHighLevelClient() {
        log.info("start init elasticsearch client");
        return new RestHighLevelClientBuilder(RestClient.builder(HttpHost.create(endpoint)).build()).build();
    }

}
