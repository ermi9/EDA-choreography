package com.eda.choreography.infra.web;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lets the editor stop and start the containers of a demo, so an audience can watch a service go
 * down while a flow runs. It passes each request on to the demo-control container
 * (deploy/demo-control), which alone talks to Docker and acts only on the containers it lists.
 *
 * <p>It exists only when {@code choreography.demo-control.url} is set. Anyone may see which
 * containers run; stopping or starting one needs the password in the {@code X-Demo-Password}
 * header. The only address it calls is the configured one.
 */
@RestController
@RequestMapping("/api/demo")
@ConditionalOnExpression("!'${choreography.demo-control.url:}'.isEmpty()")
public class DemoControlApi {

    private static final Pattern NAME = Pattern.compile("[a-z0-9][a-z0-9_-]{0,63}");

    private final URI base;
    private final byte[] password;
    private final HttpClient http;

    public DemoControlApi(
            @Value("${choreography.demo-control.url}") String url,
            @Value("${choreography.demo-control.password:}") String password) {
        if (password.isBlank()) {
            throw new IllegalStateException("choreography.demo-control.url is set, so a password is needed too");
        }
        this.base = URI.create(url.endsWith("/") ? url : url + "/");
        this.password = password.getBytes(StandardCharsets.UTF_8);
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @GetMapping("/containers")
    public ResponseEntity<String> containers() {
        return pass(HttpRequest.newBuilder(base.resolve("containers")).GET());
    }

    @PostMapping("/containers/{name}/stop")
    public ResponseEntity<String> stop(
            @PathVariable String name, @RequestHeader(value = "X-Demo-Password", required = false) String given) {
        return act(name, "stop", given);
    }

    @PostMapping("/containers/{name}/start")
    public ResponseEntity<String> start(
            @PathVariable String name, @RequestHeader(value = "X-Demo-Password", required = false) String given) {
        return act(name, "start", given);
    }

    private ResponseEntity<String> act(String name, String action, String given) {
        if (given == null || !MessageDigest.isEqual(password, given.getBytes(StandardCharsets.UTF_8))) {
            return json(401, "{\"error\":\"the password is wrong\"}");
        }
        if (!NAME.matcher(name).matches()) {
            return json(404, "{\"error\":\"no such container\"}");
        }
        var uri = base.resolve("containers/" + name + "/" + action);
        return pass(HttpRequest.newBuilder(uri).POST(HttpRequest.BodyPublishers.noBody()));
    }

    private ResponseEntity<String> pass(HttpRequest.Builder request) {
        try {
            var response = http.send(request.timeout(Duration.ofSeconds(30)).build(), HttpResponse.BodyHandlers.ofString());
            return json(response.statusCode(), response.body());
        } catch (IOException e) {
            return json(502, "{\"error\":\"demo-control cannot be reached\"}");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return json(502, "{\"error\":\"interrupted\"}");
        }
    }

    private static ResponseEntity<String> json(int status, String body) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(body);
    }
}
