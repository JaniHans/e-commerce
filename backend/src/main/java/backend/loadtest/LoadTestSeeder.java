package backend.loadtest;

import backend.entity.Authority;
import backend.entity.Category;
import backend.entity.PasswordCredential;
import backend.entity.Product;
import backend.entity.User;
import backend.enums.Role;
import backend.repository.AuthorityRepository;
import backend.repository.CategoryRepository;
import backend.repository.PasswordCredentialRepository;
import backend.repository.ProductRepository;
import backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * One-shot seeder activated by the {@code loadtest-seed} Spring profile.
 * Creates products, categories, and users so k6 scripts hit realistic data volumes.
 * <p>
 * Exits after seeding — the container shuts down automatically because
 * {@code spring.main.web-application-type=none}.
 * </p>
 */
@Component
@Profile("loadtest-seed")
@EnableConfigurationProperties(LoadTestSeederProperties.class)
public class LoadTestSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(LoadTestSeeder.class);

    private static final String[] BRANDS = {
            "NaturalMente", "CandleCraft", "WaxWorks", "GlowHouse", "ScentLab",
            "AromaVault", "FlameArt", "LightNest", "PureWick", "BurnBright"
    };

    private static final String[] CATEGORY_NAMES = {
            "Candles", "Decorations", "Gift Sets", "Scented Oils", "Accessories",
            "Seasonal", "Premium", "Eco-Friendly"
    };

    private static final String SEED_USER_PASSWORD = "LoadTest123!";
    private static final String SEED_IMAGE_KEY = "products/placeholder.jpg";

    private final LoadTestSeederProperties properties;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final AuthorityRepository authorityRepository;
    private final PasswordCredentialRepository passwordCredentialRepository;
    private final PasswordEncoder passwordEncoder;

    public LoadTestSeeder(
            LoadTestSeederProperties properties,
            CategoryRepository categoryRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            AuthorityRepository authorityRepository,
            PasswordCredentialRepository passwordCredentialRepository,
            PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.authorityRepository = authorityRepository;
        this.passwordCredentialRepository = passwordCredentialRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        log.info("LoadTestSeeder starting: products={}, users={}, stockPerProduct={}",
                properties.getProducts(), properties.getUsers(), properties.getStockPerProduct());
        List<Category> categories = seedCategories();
        seedProducts(categories);
        seedUsers();
        log.info("LoadTestSeeder finished");
    }

    @Transactional
    List<Category> seedCategories() {
        List<Category> created = new ArrayList<>();
        for (String name : CATEGORY_NAMES) {
            if (categoryRepository.existsByName(name)) {
                categoryRepository.findByName(name).ifPresent(created::add);
                continue;
            }
            Category category = new Category();
            category.setName(name);
            category.setCreatedAt(Instant.now());
            created.add(categoryRepository.save(category));
        }
        log.info("Seeded {} categories", created.size());
        return created;
    }

    @Transactional
    void seedProducts(List<Category> categories) {
        int count = properties.getProducts();
        long stock = properties.getStockPerProduct();
        String encodedHash = passwordEncoder.encode("not-used");
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        int existing = (int) productRepository.count();
        if (existing >= count) {
            log.info("Products already seeded ({} >= {}), skipping", existing, count);
            return;
        }
        int toCreate = count - existing;
        for (int i = 0; i < toCreate; i++) {
            Product product = new Product();
            product.setName(BRANDS[rng.nextInt(BRANDS.length)] + " " + randomAdjective(rng) + " Candle #" + (existing + i + 1));
            product.setDescription("A beautifully crafted candle for load testing purposes. "
                    + "Features premium wax blend and long burn time. Product variant " + (existing + i + 1) + ".");
            product.setPrice(BigDecimal.valueOf(rng.nextDouble(5.0, 120.0)).setScale(2, java.math.RoundingMode.HALF_UP));
            product.setStockQuantity(stock);
            product.setBrand(BRANDS[rng.nextInt(BRANDS.length)]);
            product.setWeightGrams(rng.nextInt(100, 2000));
            product.setCategory(categories.get(rng.nextInt(categories.size())));
            product.setImageObjectKey(SEED_IMAGE_KEY);
            product.setRatingAvg(BigDecimal.valueOf(rng.nextDouble(1.0, 5.0)).setScale(1, java.math.RoundingMode.HALF_UP));
            product.setRatingCount(rng.nextInt(0, 200));
            product.setCreatedAt(Instant.now());
            product.setUpdatedAt(Instant.now());
            productRepository.save(product);
        }
        log.info("Seeded {} products (total now {})", toCreate, existing + toCreate);
    }

    @Transactional
    void seedUsers() {
        int count = properties.getUsers();
        String hashed = passwordEncoder.encode(SEED_USER_PASSWORD);
        int created = 0;
        for (int i = 0; i < count; i++) {
            String email = "loadtest-user-" + i + "@example.test";
            if (userRepository.existsUserByEmail(email)) {
                continue;
            }
            Authority authority = new Authority();
            authority.setGoogleAuthorized(false);
            authority.setRole(Role.USER);
            authorityRepository.save(authority);

            User user = new User();
            user.setEmail(email);
            user.setCreatedAt(Instant.now());
            user.setAuthority(authority);
            userRepository.save(user);

            PasswordCredential credential = new PasswordCredential();
            credential.setHashedPassword(hashed);
            credential.setUser(user);
            credential.setCreatedAt(Instant.now());
            passwordCredentialRepository.save(credential);
            created++;
        }
        log.info("Seeded {} users (password: {})", created, SEED_USER_PASSWORD);
    }

    private static String randomAdjective(ThreadLocalRandom rng) {
        String[] adjectives = {
                "Lavender", "Vanilla", "Cedar", "Rose", "Jasmine", "Amber",
                "Sandalwood", "Eucalyptus", "Citrus", "Pine", "Bergamot", "Ocean",
                "Cinnamon", "Honey", "Sage", "Mint", "Cherry", "Coconut"
        };
        return adjectives[rng.nextInt(adjectives.length)];
    }
}
