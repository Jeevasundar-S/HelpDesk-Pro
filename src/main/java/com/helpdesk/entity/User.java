package com.helpdesk.entity;
import jakarta.persistence.*;
@Entity @Table(name="users") public class User{@Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;@Column(unique=true,nullable=false) public String username;public String fullName;@Column(unique=true) public String email;public String password;public String role;public boolean active=true;}