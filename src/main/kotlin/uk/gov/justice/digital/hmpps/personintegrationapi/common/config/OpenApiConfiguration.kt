package uk.gov.justice.digital.hmpps.personintegrationapi.common.config

import io.swagger.v3.oas.models.Components
import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Contact
import io.swagger.v3.oas.models.info.Info
import io.swagger.v3.oas.models.security.OAuthFlow
import io.swagger.v3.oas.models.security.OAuthFlows
import io.swagger.v3.oas.models.security.Scopes
import io.swagger.v3.oas.models.security.SecurityRequirement
import io.swagger.v3.oas.models.security.SecurityScheme
import io.swagger.v3.oas.models.servers.Server
import org.springdoc.core.customizers.OpenApiCustomizer
import org.springdoc.core.models.GroupedOpenApi
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.info.BuildProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfiguration(
  buildProperties: BuildProperties,
  @param:Value($$"${hmpps-auth.url}") val oauthUrl: String,
) {
  private val version: String = buildProperties.version ?: "unknown"

  @Bean
  fun customOpenAPI(): OpenAPI = OpenAPI()
    .servers(
      listOf(
        Server().url("https://person-integration-api-dev.hmpps.service.justice.gov.uk").description("dev"),
        Server().url("https://person-integration-api-preprod.hmpps.service.justice.gov.uk").description("preprod"),
        Server().url("https://person-integration-api.hmpps.service.justice.gov.uk").description("prod"),
        Server().url("http://localhost:8080").description("local"),
      ),
    )
    .info(
      Info().title("HMPPS Person Integration API").version(version)
        .contact(Contact().name("HMPPS Digital Studio").email("feedback@digital.justice.gov.uk")),
    )
    .components(
      Components().addSecuritySchemes(
        "bearer-jwt",
        SecurityScheme()
          .type(SecurityScheme.Type.HTTP)
          .scheme("bearer")
          .bearerFormat("JWT")
          .`in`(SecurityScheme.In.HEADER)
          .name("Authorization")
          .description("An HMPPS Auth access token."),
      ).addSecuritySchemes(
        "hmpps-auth",
        SecurityScheme()
          .flows(getFlows())
          .type(SecurityScheme.Type.OAUTH2)
          .openIdConnectUrl("$oauthUrl/.well-known/openid-configuration"),
      ),
    )
    .addSecurityItem(SecurityRequirement().addList("bearer-jwt", listOf("read", "write")))

  private fun getFlows(): OAuthFlows {
    val flows = OAuthFlows()
    val clientCredflow = OAuthFlow()
    clientCredflow.tokenUrl = "$oauthUrl/oauth/token"
    val scopes = Scopes()
      .addString("read", "Allows read of data")
      .addString("write", "Allows write of data")
    clientCredflow.scopes = scopes
    return flows.clientCredentials(clientCredflow)
  }

  @Bean
  fun openAPICustomiser(): OpenApiCustomizer = OpenApiCustomizer { openApi ->
    openApi.paths
      ?.values
      ?.flatMap { it.readOperations() }
      ?.forEach { it.addSecurityItem(SecurityRequirement().addList("bearer-jwt")) }
  }

  @Bean
  fun v1Api(): GroupedOpenApi = GroupedOpenApi.builder()
    .group("v1")
    .pathsToMatch("/v1/**")
    .build()

  @Bean
  fun v2Api(): GroupedOpenApi = GroupedOpenApi.builder()
    .group("v2")
    .pathsToMatch("/v2/**")
    .build()
}
