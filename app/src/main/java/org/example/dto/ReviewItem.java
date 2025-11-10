// app/src/main/java/org/example/dto/ReviewItem.java

package org.example.dto;

import java.util.List;
import java.util.UUID;

public class ReviewItem {
    public UUID product_id;
    public UUID review_id; // timeuuid represented as UUID
    public UUID user_id;
    public int rating;
    public String text;
    public List<String> media_urls;
}
