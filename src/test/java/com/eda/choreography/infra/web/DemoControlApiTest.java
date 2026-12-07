package com.eda.choreography.infra.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DemoControlApiTest {

    private final List<String> asked = new CopyOnWriteArrayList<>();
    private HttpServer control;
    private DemoControlApi api;

    @BeforeEach
    void startStub() throws IOException {
        control = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        control.createContext("/", exchange -> {
            asked.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            var body = "{\"name\":\"shop\",\"running\":false}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        control.start();
        api = new DemoControlApi("http://localhost:" + control.getAddress().getPort(), "secret");
    }

    @AfterEach
    void stopStub() {
        control.stop(0);
    }

    @Test
    void anyoneSeesTheContainers() {
        var answer = api.containers();

        assertThat(answer.getStatusCode().value()).isEqualTo(200);
        assertThat(asked).containsExactly("GET /containers");
    }

    @Test
    void stopsAContainerWithThePassword() {
        var answer = api.stop("shop", "secret");

        assertThat(answer.getStatusCode().value()).isEqualTo(200);
        assertThat(answer.getBody()).contains("\"running\":false");
        assertThat(asked).containsExactly("POST /containers/shop/stop");
    }

    @Test
    void startsAContainerWithThePassword() {
        api.start("services-b", "secret");

        assertThat(asked).containsExactly("POST /containers/services-b/start");
    }

    @Test
    void refusesAWrongOrMissingPasswordWithoutAskingDemoControl() {
        assertThat(api.stop("shop", "guess").getStatusCode().value()).isEqualTo(401);
        assertThat(api.start("shop", null).getStatusCode().value()).isEqualTo(401);
        assertThat(asked).isEmpty();
    }

    @Test
    void refusesANameThatCouldLeaveThePath() {
        assertThat(api.stop("../containers", "secret").getStatusCode().value()).isEqualTo(404);
        assertThat(api.stop("Shop?x=1", "secret").getStatusCode().value()).isEqualTo(404);
        assertThat(asked).isEmpty();
    }

    @Test
    void saysSoWhenDemoControlIsDown() {
        control.stop(0);

        assertThat(api.containers().getStatusCode().value()).isEqualTo(502);
    }

    @Test
    void needsAPasswordOnceAnAddressIsSet() {
        assertThatThrownBy(() -> new DemoControlApi("http://localhost:1", " "))
                .isInstanceOf(IllegalStateException.class);
    }
}
