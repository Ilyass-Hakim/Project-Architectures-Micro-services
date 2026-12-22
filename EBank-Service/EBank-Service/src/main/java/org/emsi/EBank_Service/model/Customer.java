package org.emsi.EBank_Service.model;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Customer {

    public static final String NOT_AVAILABLE = "Not available";

    private Long id;
    private String name;
    private String email;

    public static Customer unavailable(Long id) {
        return new Customer(id, NOT_AVAILABLE, NOT_AVAILABLE);
    }

    @JsonIgnore
    public boolean isUnavailable() {
        return NOT_AVAILABLE.equals(name);
    }
}
