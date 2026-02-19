package com.llaga.llagabackend.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class GraphRelationshipDTO {
    private Long source;
    private Long target;
    private Double weight;
}
