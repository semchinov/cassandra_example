# Cassandra homework (Java + Javalin + DataStax driver)

#### HTTP-сервис поверх Apache Cassandra для карточек товаров и отзывов.

#### Требования
•	JDK 21 (подойдёт Amazon Corretto 21 / OpenJDK 21)
•	Docker (для локального кластера Cassandra)
•	macOS/Linux (проверено на macOS)

Быстрый запуск

1) Поднять Cassandra (локально в Docker)

```bash
docker run -d --name cass1 -p 9042:9042 cassandra:4.1
```
дождаться `Startup complete`

2) Настроить config

В корне уже есть config.example:
```
contactpoint: 127.0.0.1
user:
password:
keyspace: shop
```

Скопировать в config и при необходимости отредактировать:

cp config.example config

3) Сборка и запуск

через Gradle:

```bash
./gradlew clean build
```
```bash
./gradlew :app:run --args="--config=$(pwd)/config"
```

После старта сервис слушает: http://localhost:8080/


Как тестировать (минимальный сценарий)

Заведём переменные:
```bash
PROD_ID=11111111-1111-1111-1111-111111111111
```
```bash
USER_ID=00000000-0000-0000-0000-000000000001    
```

	1.	Создать карточку (если product_id не указать — сгенерируется, но ниже для наглядности задаём сами):
```ифыр
curl -X POST http://localhost:8080/put/card \
-H 'Content-Type: application/json' \
-d '{"product_id":"'"$PROD_ID"'","name":"Coffee Mug","price_cents":1299,"currency":"RUB","category":"kitchen","media_urls":["https://ex/mug.jpg"]}'
```

Ожилдаем {"product_id":"11111111-1111-1111-1111-111111111111"}


	2.	Получить карточку:
```
curl "http://localhost:8080/get/card?product_id=$PROD_ID"
```
	3.	Список карточек по категории:
```
curl "http://localhost:8080/list/cards?category=kitchen&limit=10"
```

	4.	Добавить отзыв:
```
curl -X POST http://localhost:8080/put/review \
-H 'Content-Type: application/json' \
-d '{"product_id":"'"$PROD_ID"'","user_id":"'"$USER_ID"'","rating":5,"text":"Топ!","media_urls":[]}'
```

	5.	Список отзывов (и пагинация):
```
curl "http://localhost:8080/list/reviews?product_id=$PROD_ID&limit=1"
```

	6.	Получить конкретный отзыв:
```
REV_ID=<review_id из шагов 4/5>
```
```
curl "http://localhost:8080/get/review?product_id=$PROD_ID&review_id=$REV_ID"
```

	7.	Удалить отзыв:
```
curl -i -X DELETE "http://localhost:8080/delete/review?product_id=$PROD_ID&review_id=$REV_ID"
```
