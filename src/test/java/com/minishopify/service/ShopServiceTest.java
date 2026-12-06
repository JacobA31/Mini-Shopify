package com.minishopify.service;

import com.minishopify.dto.ShopForm;
import com.minishopify.dto.ShopListing;
import com.minishopify.exception.NotShopOwnerException;
import com.minishopify.model.Shop;
import com.minishopify.model.Role;
import com.minishopify.model.Tag;
import com.minishopify.model.UserAccount;
import com.minishopify.repository.ShopRepository;
import com.minishopify.repository.TagRepository;
import com.minishopify.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShopServiceTest {

    @Mock
    private ShopRepository shopRepository;

    @Mock
    private TagRepository tagRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    private final UserAccount merchant = new UserAccount("alice", "hash", Role.MERCHANT);

    @InjectMocks
    private ShopService shopService;

    @Test
    void createShopCleansUpAndDeduplicatesTags() {
        ShopForm form = new ShopForm();
        form.setName("  Corner Store  ");
        form.setDescription("A small local shop");
        form.setTags(List.of(" Coffee ", "coffee", ""));

        when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(merchant));
        when(tagRepository.findByName("coffee")).thenReturn(Optional.empty());
        when(tagRepository.save(any(Tag.class)))
                .thenAnswer(invocation -> (Tag) invocation.getArgument(0));
        when(shopRepository.save(any(Shop.class)))
                .thenAnswer(invocation -> (Shop) invocation.getArgument(0));

        Shop createdShop = shopService.createShop(form, "alice");

        assertSame(merchant, createdShop.getOwner());
        assertEquals("Corner Store", createdShop.getName());
        assertEquals("A small local shop", createdShop.getDescription());
        assertEquals(1, createdShop.getTags().size());
        assertEquals("coffee", createdShop.getTags().iterator().next().getName());
        verify(tagRepository).save(any(Tag.class));
        verify(shopRepository).save(createdShop);
    }

    @Test
    void createShopWithNoTagsSavesShopWithoutLookingUpTags() {
        ShopForm form = new ShopForm();
        form.setName("Tagless Shop");
        form.setTags(List.of());

        when(userAccountRepository.findByUsername("alice")).thenReturn(Optional.of(merchant));
        when(shopRepository.save(any(Shop.class)))
                .thenAnswer(invocation -> (Shop) invocation.getArgument(0));

        Shop createdShop = shopService.createShop(form, "alice");

        assertTrue(createdShop.getTags().isEmpty());
        verify(shopRepository).save(createdShop);
        verify(tagRepository, never()).findByName(anyString());
        verify(tagRepository, never()).save(any(Tag.class));
    }

    @Test
    void createShopForUnknownOwnerFails() {
        ShopForm form = new ShopForm();
        form.setName("nonexistent Shop");
        when(userAccountRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> shopService.createShop(form, "nobody"));
        verify(shopRepository, never()).save(any(Shop.class));
    }

    @Test
    void ownerCanManageTheirShop() {
        when(shopRepository.findById(1L)).thenReturn(Optional.of(new Shop("Corner Store", null, merchant)));

        shopService.checkOwner(1L, "Alice");
    }

    @Test
    void anotherMerchantMayNotManageTheShop() {
        when(shopRepository.findById(1L)).thenReturn(Optional.of(new Shop("Corner Store", null, merchant)));

        assertThrows(NotShopOwnerException.class, () -> shopService.checkOwner(1L, "bob"));
    }

    @Test
    void nobodyCanManageAShopWithoutAnOwner() {
        when(shopRepository.findById(1L)).thenReturn(Optional.of(new Shop("Old Shop", null)));

        assertThrows(NotShopOwnerException.class, () -> shopService.checkOwner(1L, "alice"));
    }

    @Test
    void searchByTagReturnsShopsWithThatTag() {
        Shop shop = new Shop("Corner Store", "A small local shop");
        shop.addTag(new Tag("coffee"));

        when(shopRepository.findByNameContainingIgnoreCase("coffee")).thenReturn(List.of());
        when(shopRepository.findByTags_NameIgnoreCase("coffee")).thenReturn(List.of(shop));

        List<Shop> results = shopService.searchShops("  coffee  ");

        assertEquals(List.of(shop), results);
    }

    @Test
    void searchMatchingNameAndTagReturnsShopOnce() {
        Shop shop = new Shop("Coffee Shop", "Fresh coffee");
        shop.addTag(new Tag("coffee"));

        when(shopRepository.findByNameContainingIgnoreCase("coffee")).thenReturn(List.of(shop));
        when(shopRepository.findByTags_NameIgnoreCase("coffee")).thenReturn(List.of(shop));

        List<Shop> results = shopService.searchShops("coffee");

        assertEquals(1, results.size());
        assertEquals(shop, results.get(0));
    }

    @Test
    void updateShopReplacesDetailsAndTags() {
        Shop shop = new Shop("Corner Store", "A small local shop");
        shop.addTag(new Tag("coffee"));
        when(shopRepository.findById(1L)).thenReturn(Optional.of(shop));
        when(tagRepository.findByName("tea")).thenReturn(Optional.empty());
        when(tagRepository.save(any(Tag.class)))
                .thenAnswer(invocation -> (Tag) invocation.getArgument(0));

        ShopForm form = new ShopForm();
        form.setName("  Tea Shop  ");
        form.setDescription("leaf tea");
        form.setTags(List.of(" Tea "));

        boolean changed = shopService.updateShop(1L, form);

        assertTrue(changed);
        assertEquals("Tea Shop", shop.getName());
        assertEquals("leaf tea", shop.getDescription());
        assertEquals(List.of("tea"), shop.getTags().stream().map(Tag::getName).toList());
    }

    @Test
    void savingWithoutChangesReportsNothingChanged() {
        Tag coffee = new Tag("coffee");
        Shop shop = new Shop("Corner Store", null);
        shop.addTag(coffee);
        when(shopRepository.findById(1L)).thenReturn(Optional.of(shop));
        when(tagRepository.findByName("coffee")).thenReturn(Optional.of(coffee));

        ShopForm form = new ShopForm();
        form.setName("Corner Store ");
        form.setDescription("");
        form.setTags(List.of("Coffee"));

        assertFalse(shopService.updateShop(1L, form));
    }

    @Test
    void searchResultsAreSortedByNameIgnoringCase() {
        Shop zebra = new Shop("Zebra Coffee", null);
        Shop apple = new Shop("apple coffee", null);
        Shop bean = new Shop("Bean Coffee", null);
        when(shopRepository.findByNameContainingIgnoreCase("coffee")).thenReturn(List.of(zebra, apple));
        when(shopRepository.findByTags_NameIgnoreCase("coffee")).thenReturn(List.of(bean));

        List<String> names = shopService.searchShops("coffee").stream().map(Shop::getName).toList();

        assertEquals(List.of("apple coffee", "Bean Coffee", "Zebra Coffee"), names);
    }

    @Test
    void homePageListsEveryShopSortedByName() {
        when(shopRepository.findAll()).thenReturn(List.of(new Shop("zebra Shop", null), new Shop("Apple Shop", null)));

        ShopListing listing = shopService.findShops(null, null);

        assertEquals(List.of("Apple Shop", "zebra Shop"), listing.shops().stream().map(Shop::getName).toList());
        assertNull(listing.activeTag());
    }

    @Test
    void tagFilterIsTrimmedAndCaseInsensitive() {
        Shop shop = new Shop("Corner Store", null);
        when(shopRepository.findByTags_NameIgnoreCase("coffee")).thenReturn(List.of(shop));

        ShopListing listing = shopService.findShops(null, "  Coffee ");

        assertEquals(List.of(shop), listing.shops());
        assertEquals("coffee", listing.activeTag());
    }

    @Test
    void blankTagShowsEveryShop() {
        when(shopRepository.findAll()).thenReturn(List.of());

        assertNull(shopService.findShops(null, "   ").activeTag());
        verify(shopRepository, never()).findByTags_NameIgnoreCase(anyString());
    }

    @Test
    void searchIgnoresTheTagFilter() {
        when(shopRepository.findByNameContainingIgnoreCase("corner")).thenReturn(List.of(new Shop("Corner Store", null)));

        ShopListing listing = shopService.findShops(" corner ", "coffee");

        assertEquals("corner", listing.query());
        assertNull(listing.activeTag());
        verify(shopRepository, never()).findByTags_NameIgnoreCase("coffee");
    }
}
