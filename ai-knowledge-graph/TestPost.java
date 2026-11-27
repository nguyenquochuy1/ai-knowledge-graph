import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class TestPost {
    public static void main(String[] args) throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(\"http://localhost:8080/api/projects\"))
                .header(\"Content-Type\", \"application/json\")
                .POST(HttpRequest.BodyPublishers.ofString(\"{\\\"name\\\": \\\"test\\\", \\\"description\\\": \\\"\\\"}\"))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        System.out.println(response.statusCode());
        System.out.println(response.body());
    }
}
