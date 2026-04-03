package backend.entity;

import backend.entity.tables_created_fields.Cart;
import backend.entity.tables_created_fields.Order;
import backend.entity.tables_created_fields.OrderItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import jakarta.persistence.Table;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;

import lombok.Getter;
import lombok.Setter;


import java.util.ArrayList;
import java.util.UUID;

@Entity
@Getter
@Setter
@Table(name = "user")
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

    private ArrayList<Order> orders = new ArrayList<>();

}
