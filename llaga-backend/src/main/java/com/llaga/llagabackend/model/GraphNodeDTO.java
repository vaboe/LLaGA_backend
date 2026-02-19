package com.llaga.llagabackend.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class GraphNodeDTO {
    private Long id;
    private String name;
    private String type;
}
