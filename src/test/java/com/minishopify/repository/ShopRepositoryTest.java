package com.minishopify.repository;

import com.minishopify.model.Role;
import com.minishopify.model.Shop;
import com.minishopify.model.Tag;
import com.minishopify.model.UserAccount;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs the search queries against an in-memory H2 database.
 */
@DataJpaTest
class ShopRepositoryTest {

    @Autowired
    private ShopRepository shopRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private EntityManager entityManager;

    @BeforeEach
    void setUp() {
        Tag coffee = tagRepository.save(new Tag("coffee"));
        Tag books = tagRepository.save(new Tag("books"));

        Shop cornerStore = new Shop("Corner Store", "A small local shop");
        cornerStore.addTag(coffee);
        cornerStore.addTag(books);
        shopRepository.save(cornerStore);

        shopRepository.save(new Shop("Book Store", "Used books"));

        // each test reads fresh from the DB
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void partialNameFindsShop() {
        List<Shop> results = shopRepository.findByNameContainingIgnoreCase("corn");

        assertEquals(1, results.size());
        assertEquals("Corner Store", results.get(0).getName());
    }

    @Test
    void nameSearchIgnoresCase() {
        List<Shop> results = shopRepository.findByNameContainingIgnoreCase("CORNER");

        assertEquals(1, results.size());
        assertEquals("Corner Store", results.get(0).getName());
    }

    @Test
    void tagSearchIgnoresCase() {
        List<Shop> results = shopRepository.findByTags_NameIgnoreCase("COFFEE");

        assertEquals(1, results.size());
        assertEquals("Corner Store", results.get(0).getName());
    }

    @Test
    void tagSearchReturnsEveryShopWithThatTag() {
        Tag coffee = tagRepository.findByName("coffee").orElseThrow();
        Shop beanShop = new Shop("Bean Shop", "Espresso drinks");
        beanShop.addTag(coffee);
        shopRepository.save(beanShop);
        entityManager.flush();
        entityManager.clear();

        List<String> names = shopRepository.findByTags_NameIgnoreCase("coffee").stream()
                .map(Shop::getName)
                .sorted()
                .toList();

        assertEquals(List.of("Bean Shop", "Corner Store"), names);
    }

    @Test
    void partialTagDoesNotMatch() {
        assertTrue(shopRepository.findByTags_NameIgnoreCase("cof").isEmpty());
    }

    @Test
    void savedShopKeepsItsOwner() {
        UserAccount merchant = userAccountRepository.save(new UserAccount("alice", "hash", Role.MERCHANT));
        Shop shop = shopRepository.save(new Shop("Alice's Shop", "Owned by Alice", merchant));
        entityManager.flush();
        entityManager.clear();

        Shop found = shopRepository.findById(shop.getId()).orElseThrow();

        assertEquals("alice", found.getOwner().getUsername());
    }

    @Test
    void dashboardFindsOnlyOwnedShopsInNameOrderWithTagsLoaded() {
        UserAccount alice = userAccountRepository.save(new UserAccount("alice", "hash", Role.MERCHANT));
        UserAccount bob = userAccountRepository.save(new UserAccount("bob", "hash", Role.MERCHANT));
        shopRepository.save(new Shop("Zebra", null, alice));
        Shop first = new Shop("Apple", null, alice);
        first.addTag(tagRepository.findByName("books").orElseThrow());
        shopRepository.save(first);
        shopRepository.save(new Shop("Bob's shop", null, bob));
        entityManager.flush();
        entityManager.clear();

        List<Shop> shops = shopRepository.findByOwner_UsernameOrderByNameAscIdAsc("alice");
        entityManager.clear();

        assertEquals(List.of("Apple", "Zebra"), shops.stream().map(Shop::getName).toList());
        assertEquals(List.of("books"), shops.get(0).getTags().stream().map(Tag::getName).toList());
        assertTrue(shopRepository.findByOwner_UsernameOrderByNameAscIdAsc("nobody").isEmpty());
    }


    @Test
    void tagFilterFindsOnlyTaggedShopsWithAllTheirTags() {
        List<Shop> coffeeShops = shopRepository.findByTags_NameIgnoreCase("coffee");

        assertEquals(1, coffeeShops.size());
        assertEquals("Corner Store", coffeeShops.get(0).getName());
        // the shop's other tag is loaded too, not only the one that was filtered on
        assertEquals(2, coffeeShops.get(0).getTags().size());
    }

    @Test
    void tagNamesInUseAreSortedAndSkipUnusedTags() {
        tagRepository.save(new Tag("unused"));
        entityManager.flush();

        assertEquals(List.of("books", "coffee"), tagRepository.findNamesInUse());
    }

}
