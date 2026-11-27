package com.aikg.service.jira;

import com.aikg.model.jira.JiraIssue;
import com.aikg.model.jira.JiraProject;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

@Service
public class JiraApiClient {

    /** Fetch all projects visible to the token */
    public Mono<List<JiraProject>> getProjects(String host, String token) {
        WebClient webClient = buildWebClient(host, token);
        return webClient.get()
                .uri("/rest/api/3/project/search")
                .retrieve()
                .bodyToMono(ProjectSearchResponse.class)
                .map(ProjectSearchResponse::getValues);
    }

    /** Fetch issues for a given JQL query (default fetches all issues) */
    public Flux<JiraIssue> getIssues(String jql, String host, String token) {
        WebClient webClient = buildWebClient(host, token);
        return webClient.get()
                .uri(uriBuilder -> uriBuilder.path("/rest/api/3/search")
                        .queryParam("jql", jql)
                        .queryParam("maxResults", 1000)
                        .build())
                .retrieve()
                .bodyToMono(IssueSearchResponse.class)
                .flatMapMany(response -> Flux.fromIterable(response.getIssues()));
    }

    private WebClient buildWebClient(String host, String token) {
        return WebClient.builder()
                .baseUrl(host)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, "application/json")
                .build();
    }

    // ----- Helper DTOs for deserialization -----
    private static class ProjectSearchResponse {
        private List<JiraProject> values;
        public List<JiraProject> getValues() { return values; }
        public void setValues(List<JiraProject> values) { this.values = values; }
    }

    private static class IssueSearchResponse {
        private List<JiraIssue> issues;
        public List<JiraIssue> getIssues() { return issues; }
        public void setIssues(List<JiraIssue> issues) { this.issues = issues; }
    }
}
