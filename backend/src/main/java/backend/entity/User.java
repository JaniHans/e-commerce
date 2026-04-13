package backend.entity;


import backend.entity.associations.Order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;


import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;

import lombok.Getter;
import lombok.Setter;


import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "app_user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotEmpty(message = "Name may not be empty")
    @Column(nullable = false)
    private String username;

    @NotEmpty
    private String hashedPassword;

    @Email
    @Column(nullable = false)
    private String email;

    private Long cartId;



    @OneToMany(fetch = FetchType.LAZY, mappedBy = "user") // user must match the field name of the Order class User object
    private List<Order> orders = new ArrayList<>();
    // OR a order ID
    private BigInteger orderId;

    @OneToOne
    private Product product;



}
