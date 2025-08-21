package io.github.huidong.yin.elasticsearchtimeindextest;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.admin.indices.alias.Alias;
import org.elasticsearch.action.admin.indices.alias.IndicesAliasesRequest;
import org.elasticsearch.action.admin.indices.alias.get.GetAliasesRequest;
import org.elasticsearch.action.admin.indices.delete.DeleteIndexRequest;
import org.elasticsearch.client.GetAliasesResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.client.indices.CreateIndexRequest;
import org.elasticsearch.client.indices.GetIndexRequest;
import org.elasticsearch.client.indices.PutIndexTemplateRequest;
import org.elasticsearch.xcontent.XContentBuilder;
import org.elasticsearch.xcontent.XContentFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
@Slf4j
public class IndexManager {

    //每分钟创建一个索引，
    //测试1:不停的往索引写入数据
    //测试2:不停的查询最近五分钟的数据

    public static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy.MM.dd-HH.mm");

    public static final String alias = "elastic-search-time-index-test";

    @Autowired
    private RestHighLevelClient client;

    @PostConstruct
    public void init() {
        createTemplate();
        manageIndices(alias, 30);
    }

    @Scheduled(cron = "0 * * * * ?")
    public void index() {
        manageIndices(alias, 30);
    }

    private void manageIndices(String alias, int keep) {
        try {
            // 当前这分钟的索引
            String currentIndex = alias + LocalDateTime.now().format(FORMATTER);
            // 下一分钟的索引
            String nextIndex = alias + LocalDateTime.now().plusMinutes(1).format(FORMATTER);
            // 半小时前的索引
            String oldIndex = alias + LocalDateTime.now().minusMinutes(keep).format(FORMATTER);

            // 1. 先移除所有索引的写索引状态，避免多个写索引冲突
            removeWriteIndexFromAlias(alias);

            // 2. 确保今天索引存在，并且别名指向今天
            createIndexIfNotExists(currentIndex, true, alias);

            // 3. 提前创建明天索引（不挂别名）
            createIndexIfNotExists(nextIndex, false, alias);

            // 4. 删除七天前的索引
            deleteIndexIfExists(oldIndex);

        } catch (Exception e) {
            log.error("Error managing metrics indices", e);
        }
    }

    public void removeWriteIndexFromAlias(String alias) {
        try {
            // 获取别名下的所有索引
            GetAliasesRequest getAliasesRequest = new GetAliasesRequest(alias);
            GetAliasesResponse getAliasesResponse = client.indices().getAlias(getAliasesRequest, RequestOptions.DEFAULT);

            if (getAliasesResponse.getAliases().isEmpty()) {
                return; // 别名不存在，无需处理
            }

            // 移除所有索引的写索引状态
            IndicesAliasesRequest aliasRequest = new IndicesAliasesRequest();
            for (String indexName : getAliasesResponse.getAliases().keySet()) {
                aliasRequest.addAliasAction(new IndicesAliasesRequest.AliasActions(IndicesAliasesRequest.AliasActions.Type.ADD)
                        .index(indexName)
                        .alias(alias)
                        .writeIndex(false));
            }

            client.indices().updateAliases(aliasRequest, RequestOptions.DEFAULT);
            log.info("Removed write index status from all indices under alias: {}", alias);

        } catch (Exception e) {
            log.error("removeWriteIndexFromAlias alias : {} , error : {}", alias, e.getMessage(), e);
        }
    }

    public void deleteIndexIfExists(String indexName) {
        try {
            GetIndexRequest request = new GetIndexRequest(indexName);
            boolean exists = client.indices().exists(request, RequestOptions.DEFAULT);
            if (exists) {
                DeleteIndexRequest deleteRequest = new DeleteIndexRequest(indexName);
                client.indices().delete(deleteRequest, RequestOptions.DEFAULT);
                log.info("Deleted old index {}", indexName);
            }
        } catch (Exception e) {
            log.error("delete index failed  {} with : {}", indexName, e.getMessage(), e);
        }
    }

    public void createIndexIfNotExists(String indexName, boolean withAlias, String alias) {
        try {
            GetIndexRequest request = new GetIndexRequest(indexName);
            boolean exists = client.indices().exists(request, RequestOptions.DEFAULT);
            if (!exists) {
                CreateIndexRequest createRequest = new CreateIndexRequest(indexName);
                if (withAlias) {
                    createRequest.alias(new Alias(alias).writeIndex(true));
                }
                client.indices().create(createRequest, RequestOptions.DEFAULT);
                log.info("Created index {}", indexName);
            } else if (withAlias) {
                // 确保别名切到当前索引
                IndicesAliasesRequest aliasRequest = new IndicesAliasesRequest();
                aliasRequest.addAliasAction(new IndicesAliasesRequest.AliasActions(IndicesAliasesRequest.AliasActions.Type.ADD)
                        .index(indexName)
                        .alias(alias)
                        .writeIndex(true));
                client.indices().updateAliases(aliasRequest, RequestOptions.DEFAULT);
                log.info("Ensured alias {} points to {}", alias, indexName);
            }
        } catch (Exception e) {
            log.error("createIndexIfNotExists index : {} , alias : {} , error : {}", indexName, alias, e.getMessage(), e);
        }
    }


    public void createTemplate() {
        try {
            // 模板名称
            String templateName = alias + "_template";

            // 匹配的索引模式
            String indexPattern = alias + "*";

            // 构建 mapping
            XContentBuilder builder = XContentFactory.jsonBuilder();
            builder.startObject();
            {
                builder.startObject("mappings");
                {
                    builder.startObject("properties");
                    {
                        builder.startObject("name").field("type", "keyword").endObject();
                        builder.startObject("email").field("type", "keyword").endObject();
                        builder.startObject("phone").field("type", "keyword").endObject();
                        builder.startObject("createTime").field("type", "long").endObject();
                    }
                    builder.endObject();
                }
                builder.endObject();
            }
            builder.endObject();

            // 创建模板请求
            PutIndexTemplateRequest request = new PutIndexTemplateRequest(templateName)
                    .patterns(java.util.Collections.singletonList(indexPattern))
                    .source(builder);

            // 发送请求
            client.indices().putTemplate(request, RequestOptions.DEFAULT);

            log.info("索引模板 {} 创建成功，匹配模式：{}", templateName, indexPattern);
        } catch (Exception e) {
            log.error("createTemplate error : {}", e.getMessage(), e);
        }
    }
}
