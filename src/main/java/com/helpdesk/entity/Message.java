package com.helpdesk.entity;
import jakarta.persistence.*;import java.time.*;
@Entity @Table(name="ticket_messages") public class Message{@Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;@ManyToOne public Ticket ticket;@ManyToOne public User author;@Column(length=5000) public String body;public LocalDateTime createdAt=LocalDateTime.now();}