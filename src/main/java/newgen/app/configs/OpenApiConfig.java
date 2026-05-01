package newgen.app.configs;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI newgenOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Newgen Integration API")
                        .version("v1")
                        .description("OpenAPI documentation for Newgen Integration Service.")
                        .contact(new Contact().name("Newgen Team")));
    }
}
