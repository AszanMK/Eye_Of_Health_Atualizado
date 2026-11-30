package com.eyeofhealth.backend.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "pacientes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "id")
public class Paciente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;
    
    @Column(unique = true)
    private String cpf;
    
    private String email;
    private String telefone;
    
    private LocalDate dataNascimento;
    
    // Um campo útil para vincular ao sistema da clínica/hospital
    private String numeroProntuario; 
}