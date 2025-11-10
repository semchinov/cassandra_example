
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

