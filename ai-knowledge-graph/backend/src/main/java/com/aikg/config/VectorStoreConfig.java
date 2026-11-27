package com.aikg.config;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class VectorStoreConfig {

    @Value("${spring.datasource.url}")
    private String url;

    @Value("${spring.datasource.username}")
    private String username;

    @Value("${spring.datasource.password}")
    private String password;

    @Bean
    public EmbeddingModel embeddingModel() {
        return new AllMiniLmL6V2EmbeddingModel();
    }

    @Bean
    public EmbeddingStore<TextSegment> embeddingStore() {
        String cleanUrl = url.replace("jdbc:postgresql://", "");
        String host = cleanUrl.split(":")[0];
        String portStr = cleanUrl.split(":")[1].split("/")[0].split("\\?")[0];
        String database = cleanUrl.split("/")[1].split("\\?")[0];

        return PgVectorEmbeddingStore.builder()
                .host(host)
                .port(Integer.parseInt(portStr))
                .database(database)
                .user(username)
                .password(password)
                .table("document_chunks")
                .dimension(384)
                .createTable(true) 
                .dropTableFirst(false)
                .build();
    }
}
