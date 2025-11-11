
```bash
docker run -d --name cass1 \
  -p 9042:9042 \
  -e CASSANDRA_CLUSTER_NAME=local \
  -e CASSANDRA_NUM_TOKENS=16 \
  cassandra:4.1
```

```bash
docker exec -it cass1 cqlsh
```

```bash
docker ps --filter name=cass1 --format 'table {{.Names}}\t{{.Status}}\t{{.Ports}}'
```

```bash
docker logs -f --tail=200 cass1
```

```cql
CREATE KEYSPACE IF NOT EXISTS shop
WITH replication = {'class': 'SimpleStrategy', 'replication_factor' : 1};
```

```cql
CREATE TABLE IF NOT EXISTS shop.product_card_by_id (
  product_id   uuid PRIMARY KEY,
  name         text,
  price_cents  int,
  currency     text,
  category     text,
  media_urls   list<text>,   /* картинки/видео URL */
  updated_at   timestamp
);
```

```cql
CREATE TABLE IF NOT EXISTS shop.product_card_by_category (
  category     text,
  product_id   uuid,
  name         text,
  price_cents  int,
  currency     text,
  PRIMARY KEY (category, product_id)
) WITH CLUSTERING ORDER BY (product_id ASC);
```

```cql
CREATE TABLE IF NOT EXISTS shop.review_by_product (
  product_id   uuid,
  review_id    timeuuid,          /* как clustering-ключ: время + уникальность */
  user_id      uuid,
  rating       tinyint,           /* 1..5 */
  text         text,
  media_urls   list<text>,
  PRIMARY KEY (product_id, review_id)
) WITH CLUSTERING ORDER BY (review_id DESC);
```

```bash
./gradlew :app:run --args="--config=$(pwd)/config" --stacktrace --info
```

```bash
PROD_ID=11111111-1111-1111-1111-111111111111
```
```bash
PROD_ID=11111111-1111-1111-1111-111111111111
```
```bash
curl -X POST http://localhost:8080/put/card \
  -H 'Content-Type: application/json' \
  -d '{"product_id":"'"$PROD_ID"'","name":"Coffee Mug","price_cents":1299,"currency":"RUB","category":"kitchen","media_urls":["https://ex/mug.jpg"]}'
```
```bash
curl "http://localhost:8080/get/card?product_id=$PROD_ID"
```
```bash
curl "http://localhost:8080/list/cards?category=kitchen&limit=10"
```
```bash
USER_ID=00000000-0000-0000-0000-000000000001
```
```bash
curl -X POST http://localhost:8080/put/review \
  -H 'Content-Type: application/json' \
  -d '{"product_id":"'"$PROD_ID"'","user_id":"'"$USER_ID"'","rating":5,"text":"Топ!","media_urls":[]}'
```
```bash
curl "http://localhost:8080/list/reviews?product_id=$PROD_ID&limit=1"
```
```bash
REV_ID=fd5c2150-bf14-11f0-9dc9-71f93788d8e9
```
```bash
curl "http://localhost:8080/get/review?product_id=$PROD_ID&review_id=$REV_ID"
```

```bash
curl -X DELETE "http://localhost:8080/delete/review?product_id=$PROD_ID&review_id=$REV_ID" -i
```