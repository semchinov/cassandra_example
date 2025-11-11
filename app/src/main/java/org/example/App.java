// app/src/main/java/org/example/App.java

package org.example;

import io.javalin.Javalin;
import io.javalin.http.BadRequestResponse;
import org.example.dto.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.UUID;

public class App {
    public static void main(String[] args) throws Exception {
        // --config=... или APP_CONFIG, иначе ./config
        String cfgPath = Arrays.stream(args)
                .filter(a -> a.startsWith("--config="))
                .map(a -> a.substring("--config=".length()))
                .findFirst()
                .orElseGet(() -> System.getenv().getOrDefault("APP_CONFIG", "config"));

        Config cfg = Config.load(cfgPath);

        // 1) Держим открытыми до остановки
        var session = CassandraStore.buildSession(cfg);
        var store   = new CassandraStore(session, cfg.keyspace());

        // 2) Закрытие по остановке JVM/сервера
        AtomicBoolean closed = new AtomicBoolean(false);
        Runnable safeClose = () -> {
            if (closed.compareAndSet(false, true)) {
                try { store.close(); } catch (Exception ignored) {}
            }
        };
        Runtime.getRuntime().addShutdownHook(new Thread(safeClose));

        Javalin app = Javalin.create(conf -> conf.bundledPlugins.enableRouteOverview("/routes"))
                .events(ev -> ev.serverStopped(() -> safeClose.run()))
                .start(8080);

        // --- Роуты ---
        app.get("/get/card", ctx -> {
            String pid = ctx.queryParam("product_id");
            if (pid == null) throw new BadRequestResponse("product_id is required");
            var card = store.getCard(UUID.fromString(pid)).orElse(null);
            if (card == null) { ctx.status(404); return; }
            ctx.json(card);
        });

        app.get("/list/cards", ctx -> {
            String category = Objects.requireNonNull(ctx.queryParam("category"), "category required");
            int limit = Optional.ofNullable(ctx.queryParam("limit")).map(Integer::parseInt).orElse(20);
            String page = ctx.queryParam("page");
            Map<String,String> next = new HashMap<>();
            var items = store.listCards(category, limit, page, next);
            Map<String,Object> resp = new LinkedHashMap<>();
            resp.put("items", items);
            if (next.containsKey("page")) resp.put("next_page", next.get("page"));
            ctx.json(resp);
        });

        app.post("/put/card", ctx -> {
            PutCardRequest req = ctx.bodyAsClass(PutCardRequest.class);
            if (req.name == null || req.price_cents == null || req.currency == null || req.category == null)
                throw new BadRequestResponse("name, price_cents, currency, category are required");
            UUID id = store.putCard(req);
            ctx.json(Map.of("product_id", id));
        });

        app.get("/get/review", ctx -> {
            String pid = ctx.queryParam("product_id");
            String rid = ctx.queryParam("review_id");
            if (pid == null || rid == null) throw new BadRequestResponse("product_id and review_id are required");
            var it = store.getReview(UUID.fromString(pid), UUID.fromString(rid)).orElse(null);
            if (it == null) { ctx.status(404); return; }
            ctx.json(it);
        });

        app.get("/list/reviews", ctx -> {
            String pid = Objects.requireNonNull(ctx.queryParam("product_id"), "product_id required");
            int limit = Optional.ofNullable(ctx.queryParam("limit")).map(Integer::parseInt).orElse(20);
            String page = ctx.queryParam("page");
            ctx.json(store.listReviews(UUID.fromString(pid), limit, page));
        });

        app.post("/put/review", ctx -> {
            PutReviewRequest req = ctx.bodyAsClass(PutReviewRequest.class);
            if (req.product_id == null || req.user_id == null)
                throw new BadRequestResponse("product_id and user_id are required");
            if (req.rating < 1 || req.rating > 5)
                throw new BadRequestResponse("rating must be 1..5");
            ctx.json(store.putReview(req));
        });

        app.delete("/delete/review", ctx -> {
            var pid = UUID.fromString(Objects.requireNonNull(ctx.queryParam("product_id")));
            var rid = UUID.fromString(Objects.requireNonNull(ctx.queryParam("review_id")));
            store.deleteReview(pid, rid);
            ctx.status(204);
        });

        // Healthcheck
        app.get("/health", ctx -> {
            var row = session.execute("SELECT data_center FROM system.local").one();
            ctx.json(Map.of("status","ok","dc", row.getString("data_center")));
        });
    }
}
