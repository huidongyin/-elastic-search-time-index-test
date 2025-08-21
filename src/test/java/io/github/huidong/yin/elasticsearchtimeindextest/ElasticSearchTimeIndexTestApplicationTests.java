package io.github.huidong.yin.elasticsearchtimeindextest;

import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.action.index.IndexResponse;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.client.indices.GetIndexRequest;
import org.elasticsearch.client.indices.GetIndexResponse;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.elasticsearch.xcontent.XContentType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@SpringBootTest
@Slf4j
class ElasticSearchTimeIndexTestApplicationTests {

    @Autowired
    private RestHighLevelClient client;

    @Test
    void contextLoads() {
        printIndex();
    }

    private void printIndex() {
        try {
            GetIndexResponse response = client.indices().get(new GetIndexRequest(IndexManager.alias), RequestOptions.DEFAULT);
            String[] indices = response.getIndices();
            log.info("===current index is ======");
            for (String index : indices) {
                log.info("index:{}", index);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


    @Test
    void test() throws Exception {

        new Thread(() -> {
            while (true) {
                try {
                    // 构造文档数据
                    Map<String, Object> jsonMap = new HashMap<>();
                    jsonMap.put("name", UUID.randomUUID().toString().substring(0, 5));
                    jsonMap.put("email", jsonMap.get("name") + "@example.com");
                    jsonMap.put("phone", "13800001111");
                    jsonMap.put("createTime", System.currentTimeMillis());

                    // 创建 IndexRequest
                    IndexRequest request = new IndexRequest(IndexManager.alias)
                            .id(UUID.randomUUID().toString())
                            .source(jsonMap, XContentType.JSON);

                    // 执行保存
                    IndexResponse response = client.index(request, RequestOptions.DEFAULT);
                    TimeUnit.SECONDS.sleep(5);
                } catch (Exception e) {
                    log.error("save data , {}", e.getMessage(), e);
                }
            }


        }).start();

        new Thread(() -> {
            while (true) {
                try {
                    SearchSourceBuilder builder = new SearchSourceBuilder();
                    builder.from(0);
                    builder.size(1000);
                    builder.query(QueryBuilders.rangeQuery("createTime").gte(System.currentTimeMillis() - 10 * 60 * 1000L).lte(System.currentTimeMillis()));

                    SearchRequest searchRequest = new SearchRequest(IndexManager.alias).source(builder);

                    SearchResponse response = client.search(searchRequest, RequestOptions.DEFAULT);
                    SearchHit[] hits = response.getHits().getHits();
                    log.info("search hits: ====================");
                    for (SearchHit hit : hits) {
                        log.info("hit:{}", hit.getSourceAsString());
                    }
                    TimeUnit.SECONDS.sleep(60);
                } catch (Exception e) {
                    log.error("search data , {}", e.getMessage(), e);
                }
            }


        }).start();

        while (true) {
            printIndex();
            TimeUnit.MINUTES.sleep(1);
        }
    }


}
