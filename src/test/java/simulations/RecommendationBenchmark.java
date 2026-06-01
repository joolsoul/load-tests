package simulations;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;

import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.stream.Stream;

import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

public class RecommendationBenchmark extends Simulation {

    // === Конфигурация ===
    static final String BASE_URL = System.getProperty("baseUrl", "http://localhost:8085");
    static final int USERS = Integer.getInteger("users", 50);
    static final int DURATION_SECONDS = Integer.getInteger("duration", 60);
    static final int RAMP_SECONDS = Integer.getInteger("ramp", 10);
    static final int MAX_USER_ID = Integer.getInteger("maxUserId", 5010);
    static final int MAX_PRODUCT_ID = Integer.getInteger("maxProductId", 3005);
    static final int MIN_PRODUCT_ID = Integer.getInteger("minProductId", 6);

    // === HTTP Protocol ===
    HttpProtocolBuilder httpProtocol = http
            .baseUrl(BASE_URL)
            .acceptHeader("application/json")
            .contentTypeHeader("application/json");

    // === Feeders ===
    Iterator<Map<String, Object>> userIdFeeder = Stream.generate(() -> {
        Random rnd = new Random();
        return Map.<String, Object>of("userId", rnd.nextInt(MAX_USER_ID) + 1);
    }).iterator();

    Iterator<Map<String, Object>> productIdFeeder = Stream.generate(() -> {
        Random rnd = new Random();
        return Map.<String, Object>of("productId", rnd.nextInt(MAX_PRODUCT_ID - MIN_PRODUCT_ID + 1) + MIN_PRODUCT_ID);
    }).iterator();

    // === Сценарии ===

    // Персональные рекомендации
    ScenarioBuilder personalRecommendations = scenario("Personal Recommendations")
            .during(Duration.ofSeconds(DURATION_SECONDS))
            .on(
                    feed(userIdFeeder)
                            .exec(http("GET /recommendations/user/{userId}")
                                    .get("/api/recommendations/user/#{userId}?limit=10")
                                    .check(status().is(200))
                                    .check(jsonPath("$.strategy").saveAs("strategy"))
                            )
                            .pause(Duration.ofMillis(100), Duration.ofMillis(500))
            );

    // Похожие товары
    ScenarioBuilder similarProducts = scenario("Similar Products")
            .during(Duration.ofSeconds(DURATION_SECONDS))
            .on(
                    feed(productIdFeeder)
                            .exec(http("GET /recommendations/similar/{productId}")
                                    .get("/api/recommendations/similar/#{productId}?limit=10")
                                    .check(status().is(200))
                            )
                            .pause(Duration.ofMillis(100), Duration.ofMillis(500))
            );

    // Смешанная нагрузка (реалистичная)
    ScenarioBuilder mixedWorkload = scenario("Mixed Workload")
            .during(Duration.ofSeconds(DURATION_SECONDS))
            .on(
                    randomSwitch().on(
                                    percent(70.0).then(
                                            feed(userIdFeeder)
                                                    .exec(http("Personal Recs")
                                                            .get("/api/recommendations/user/#{userId}?limit=10")
                                                            .check(status().is(200))
                                                    )
                                    ),
                                    percent(30.0).then(
                                            feed(productIdFeeder)
                                                    .exec(http("Similar Products")
                                                            .get("/api/recommendations/similar/#{productId}?limit=10")
                                                            .check(status().is(200))
                                                    )
                                    )
                            )
                            .pause(Duration.ofMillis(100), Duration.ofMillis(500))
            );

    // === Профили нагрузки ===
    {
        String profile = System.getProperty("profile", "mixed");

        switch (profile) {
            case "personal":
                setUp(
                        personalRecommendations.injectOpen(
                                rampUsers(USERS).during(Duration.ofSeconds(RAMP_SECONDS))
                        )
                ).protocols(httpProtocol);
                break;

            case "similar":
                setUp(
                        similarProducts.injectOpen(
                                rampUsers(USERS).during(Duration.ofSeconds(RAMP_SECONDS))
                        )
                ).protocols(httpProtocol);
                break;

            case "stress":
                setUp(
                        mixedWorkload.injectOpen(
                                rampUsers(USERS).during(Duration.ofSeconds(RAMP_SECONDS)),
                                constantUsersPerSec(USERS).during(Duration.ofSeconds(DURATION_SECONDS))
                        )
                ).protocols(httpProtocol);
                break;

            default: // "mixed"
                setUp(
                        mixedWorkload.injectOpen(
                                rampUsers(USERS).during(Duration.ofSeconds(RAMP_SECONDS))
                        )
                ).protocols(httpProtocol);
                break;
        }
    }
}