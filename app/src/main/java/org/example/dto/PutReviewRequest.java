// app/src/main/java/org/example/dto/PutReviewRequest.java

package org.example.dto;

import java.util.List;
import java.util.UUID;

public class PutReviewRequest {
    public UUID product_id;
    public UUID user_id;
    public int rating;          // 1..5 validate in code
    public String text;
    public List<String> media_urls;
}