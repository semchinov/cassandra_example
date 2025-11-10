// app/src/main/java/org/example/dto/ProductCard.java

package org.example.dto;

import java.util.List;
import java.util.UUID;

public class ProductCard {
    public UUID product_id;
    public String name;
    public Integer price_cents;
    public String currency;
    public String category;
    public List<String> media_urls;
    public Long updated_at; // epoch millis
    public ProductCard() {}
}
