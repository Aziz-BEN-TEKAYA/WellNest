package tn.esprit.ms6;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.Bean;
import tn.esprit.ms6.mapper.CategoryMapper;
import tn.esprit.ms6.repository.CategoryRepository;
import tn.esprit.ms6.repository.ProductRepository;
import tn.esprit.ms6.service.CategoryService;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication
@EnableFeignClients
@EnableDiscoveryClient
public class Ms6Application {

    public static void main(String[] args) {
        SpringApplication.run(Ms6Application.class, args);
    }
    @Bean("categoryService")
    public CategoryService categoryService(CategoryRepository categoryRepository, ProductRepository productRepository, CategoryMapper categoryMapper){
        return new CategoryService(categoryRepository, productRepository, categoryMapper);
    }

}
