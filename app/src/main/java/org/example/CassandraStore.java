// app/src/main/java/org/example/CassandraStore.java

package org.example;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.CqlSessionBuilder;
import com.datastax.oss.driver.api.core.ConsistencyLevel;
import com.datastax.oss.driver.api.core.cql.*;
import com.datastax.oss.driver.api.core.uuid.Uuids;
import org.example.dto.*;

import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

public class CassandraStore implements AutoCloseable {
    private final CqlSession session;
    private final String keyspace;

    private final PreparedStatement selCardById;
    private final PreparedStatement insCardById;
    private final PreparedStatement insCardByCat;
    private final PreparedStatement selCardsByCat;

    private final PreparedStatement selReview;
    private final PreparedStatement selReviewsByProduct;
    private final PreparedStatement insReview;
    private final PreparedStatement delReview;

    public static CqlSession buildSession(Config cfg) {
        CqlSessionBuilder b = CqlSession.builder();
        for (String cp : cfg.contactPoints()) {
            b.addContactPoint(new InetSocketAddress(cp, 9042));
        }
        // Docker-кластер по умолчанию с DC "datacenter1"
        b.withLocalDatacenter("datacenter1");
        if (!cfg.user().isEmpty()) {
            b.withAuthCredentials(cfg.user(), cfg.password());
        }
        return b.build();
    }

    public CassandraStore(CqlSession session, String keyspace) {
        this.session = session;
        this.keyspace = keyspace;

        // DDL на старте
        session.execute("CREATE KEYSPACE IF NOT EXISTS " + keyspace +
                " WITH replication = {'class':'SimpleStrategy','replication_factor':1}");
        session.execute("""
          CREATE TABLE IF NOT EXISTS %s.product_card_by_id(
            product_id uuid PRIMARY KEY,
            name text, price_cents int, currency text, category text,
            media_urls list<text>, updated_at timestamp
          )""".formatted(keyspace));
        session.execute("""
          CREATE TABLE IF NOT EXISTS %s.product_card_by_category(
            category text, product_id uuid, name text, price_cents int, currency text,
            PRIMARY KEY (category, product_id)
          ) WITH CLUSTERING ORDER BY (product_id ASC)""".formatted(keyspace));
        session.execute("""
          CREATE TABLE IF NOT EXISTS %s.review_by_product(
            product_id uuid, review_id timeuuid, user_id uuid, rating tinyint,
            text text, media_urls list<text>,
            PRIMARY KEY (product_id, review_id)
          ) WITH CLUSTERING ORDER BY (review_id DESC)""".formatted(keyspace));

        // Prepared
        selCardById = session.prepare("SELECT product_id,name,price_cents,currency,category,media_urls,updated_at FROM "
                + keyspace + ".product_card_by_id WHERE product_id=?");
        insCardById = session.prepare("INSERT INTO " + keyspace + ".product_card_by_id "
                + "(product_id,name,price_cents,currency,category,media_urls,updated_at) VALUES (?,?,?,?,?,?,?)");
        insCardByCat = session.prepare("INSERT INTO " + keyspace + ".product_card_by_category "
                + "(category,product_id,name,price_cents,currency) VALUES (?,?,?,?,?)");
        selCardsByCat = session.prepare("SELECT category,product_id,name,price_cents,currency FROM "
                + keyspace + ".product_card_by_category WHERE category=?");

        selReview = session.prepare("SELECT product_id,review_id,user_id,rating,text,media_urls FROM "
                + keyspace + ".review_by_product WHERE product_id=? AND review_id=?");
        selReviewsByProduct = session.prepare("SELECT product_id,review_id,user_id,rating,text,media_urls FROM "
                + keyspace + ".review_by_product WHERE product_id=?");
        insReview = session.prepare("INSERT INTO " + keyspace + ".review_by_product "
                + "(product_id,review_id,user_id,rating,text,media_urls) VALUES (?,?,?,?,?,?)");
        delReview = session.prepare("DELETE FROM " + keyspace
                + ".review_by_product WHERE product_id=? AND review_id=?");
    }

    public Optional<ProductCard> getCard(UUID productId) {
        Row r = session.execute(selCardById.bind(productId)
                .setConsistencyLevel(ConsistencyLevel.ONE)).one();
        if (r == null) return Optional.empty();
        ProductCard pc = new ProductCard();
        pc.product_id = r.getUuid("product_id");
        pc.name = r.getString("name");
        pc.price_cents = r.getInt("price_cents");
        pc.currency = r.getString("currency");
        pc.category = r.getString("category");
        pc.media_urls = r.getList("media_urls", String.class);
        Instant ts = r.getInstant("updated_at");
        pc.updated_at = ts == null ? null : ts.toEpochMilli();
        return Optional.of(pc);
    }

    public UUID putCard(PutCardRequest req) {
        UUID productId = (req.product_id != null) ? req.product_id : UUID.randomUUID();
        long now = System.currentTimeMillis();
        session.execute(insCardById.bind(productId, req.name, req.price_cents, req.currency,
                req.category, req.media_urls, java.time.Instant.ofEpochMilli(now)));
        session.execute(insCardByCat.bind(req.category, productId, req.name, req.price_cents, req.currency));
        return productId;
    }

    public List<ProductCardShort> listCards(String category, int limit, String pagingStateBase64, Map<String,String> outNextPage) {
        BoundStatement bs = selCardsByCat.bind(category).setPageSize(Math.max(1, Math.min(limit, 200)));
        if (pagingStateBase64 != null && !pagingStateBase64.isBlank()) {
            byte[] decoded = Base64.getDecoder().decode(pagingStateBase64);
            bs = bs.setPagingState(ByteBuffer.wrap(decoded));
        }
        ResultSet rs = session.execute(bs);
        List<ProductCardShort> out = new ArrayList<>();
        int available = rs.getAvailableWithoutFetching();   // только текущая страница
        for (int i = 0; i < available; i++) {
            Row r = rs.one();
            if (r == null) break;
            ProductCardShort s = new ProductCardShort();
            s.category = r.getString("category");
            s.product_id = r.getUuid("product_id");
            s.name = r.getString("name");
            s.price_cents = r.getInt("price_cents");
            s.currency = r.getString("currency");
            out.add(s);
        }
        ByteBuffer ps = rs.getExecutionInfo().getPagingState();
        if (ps != null) {
            ByteBuffer dup = ps.duplicate();
            byte[] bytes = new byte[dup.remaining()];
            dup.get(bytes);
            outNextPage.put("page", Base64.getEncoder().encodeToString(bytes));
        }
        return out;
    }

    public Optional<ReviewItem> getReview(UUID productId, UUID reviewId) {
        Row r = session.execute(selReview.bind(productId, reviewId)).one();
        if (r == null) return Optional.empty();
        return Optional.of(mapReview(r));
    }

    public Map<String,Object> putReview(PutReviewRequest req) {
        if (req.rating < 1 || req.rating > 5) throw new IllegalArgumentException("rating must be 1..5");
        UUID reviewId = Uuids.timeBased();
        session.execute(insReview.bind(req.product_id, reviewId, req.user_id, (byte) req.rating, req.text, req.media_urls));
        return Map.of("product_id", req.product_id, "review_id", reviewId);
    }

    public Map<String,Object> listReviews(UUID productId, int limit, String pagingStateBase64) {
        BoundStatement bs = selReviewsByProduct.bind(productId).setPageSize(Math.max(1, Math.min(limit, 200)));
        if (pagingStateBase64 != null && !pagingStateBase64.isBlank()) {
            byte[] decoded = Base64.getDecoder().decode(pagingStateBase64);
            bs = bs.setPagingState(ByteBuffer.wrap(decoded));
        }
        ResultSet rs = session.execute(bs);

        List<ReviewItem> page = new ArrayList<>();
        int available = rs.getAvailableWithoutFetching();
        for (int i = 0; i < available; i++) {
            Row r = rs.one();
            if (r == null) break;
            page.add(mapReview(r));
        }

        String next = null;
        ByteBuffer ps = rs.getExecutionInfo().getPagingState();
        if (ps != null) {
            ByteBuffer dup = ps.duplicate();
            byte[] bytes = new byte[dup.remaining()];
            dup.get(bytes);
            next = Base64.getEncoder().encodeToString(bytes);
        }
        Map<String,Object> resp = new LinkedHashMap<>();
        resp.put("items", page);
        if (next != null) resp.put("next_page", next);
        return resp;
    }

    private ReviewItem mapReview(Row r) {
        ReviewItem it = new ReviewItem();
        it.product_id = r.getUuid("product_id");
        it.review_id  = r.getUuid("review_id");
        it.user_id    = r.getUuid("user_id");
        it.rating     = r.getByte("rating");
        it.text       = r.getString("text");
        it.media_urls = r.getList("media_urls", String.class);
        return it;
    }

    public void deleteReview(UUID productId, UUID reviewId) {
        session.execute(delReview.bind(productId, reviewId));
    }

    @Override public void close() { session.close(); }
}
