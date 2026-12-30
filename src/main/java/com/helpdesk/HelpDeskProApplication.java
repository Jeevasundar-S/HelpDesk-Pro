package com.helpdesk;
import org.springframework.boot.*;import org.springframework.boot.autoconfigure.*;import org.springframework.context.annotation.Bean;import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;import com.helpdesk.entity.User;import com.helpdesk.repo.UserRepository;
@SpringBootApplication public class HelpDeskProApplication{
 public static void main(String[] a){SpringApplication.run(HelpDeskProApplication.class,a);}
 @Bean BCryptPasswordEncoder encoder(){return new BCryptPasswordEncoder();}
 @Bean CommandLineRunner seed(UserRepository r,BCryptPasswordEncoder e){return a->{seed(r,e,"admin","Admin User","admin@helpdesk.local","ADMIN");seed(r,e,"lead","Team Lead","lead@helpdesk.local","TEAM_LEAD");seed(r,e,"agent","Support Agent","agent@helpdesk.local","AGENT");seed(r,e,"customer","Demo Customer","customer@helpdesk.local","REQUESTER");};}
 void seed(UserRepository r,BCryptPasswordEncoder e,String un,String name,String email,String role){if(r.findByUsername(un).isEmpty()){User u=new User();u.username=un;u.fullName=name;u.email=email;u.password=e.encode("Password@123");u.role=role;u.active=true;r.save(u);}}
}