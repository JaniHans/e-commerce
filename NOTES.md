# @Bean and JwtEncoder in SpringSecurity configuration 
1. At application Spring calls jwtSigning because its registered as a Bean
2. jwtSigning() from the JwtEncoder interface provides a NimbusJwtEncoder class that signs the token 
3. Spring stores that returned object in the container some where in memory
4. When creating JwtTokenService Spring sees the constructor needs a JwtEncoder
5. Spring injects the already created object returned by jwtSigning()
6. Your field name is jwtEncoder. so you call jwtencoder.encode() which returns that JwtEncoder object from jwtSigning
7. jwtEncoder is the injected NimbusJwtEncoder implementation
   - header - produced by the encoder unless you pass an explicitly JWsHeader
   - .payload - produced from JwtClaimsSet
   - .signature - produced by NimbusJwtEncoder using the configured secret key