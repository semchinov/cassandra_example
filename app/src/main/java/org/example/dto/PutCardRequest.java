// app/src/main/java/org/example/dto/PutCardRequest.java

package org.example.dto;

import java.util.List;
import java.util.UUID;

public class PutCardRequest {
    public UUID product_id; // optional
    public String name;
    public Integer price_cents;
    public String currency;
    public String category;
    public List<String> media_urls;
}