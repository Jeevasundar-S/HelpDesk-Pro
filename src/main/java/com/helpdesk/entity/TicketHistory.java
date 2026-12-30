package com.helpdesk.entity;
import jakarta.persistence.*;import java.time.*;
@Entity @Table(name="ticket_history") public class TicketHistory{@Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;@ManyToOne public Ticket ticket;@ManyToOne public User actor;public String action;@Column(length=2000) public String details;public LocalDateTime createdAt=LocalDateTime.now();}