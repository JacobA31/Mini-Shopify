package com.minishopify.service;

import com.minishopify.dto.ShopDetails;
import com.minishopify.dto.ShopForm;
import com.minishopify.dto.ShopListing;
import com.minishopify.exception.NotShopOwnerException;
import com.minishopify.exception.ShopNotFoundException;
import com.minishopify.model.Shop;
import com.minishopify.model.Tag;
import com.minishopify.model.UserAccount;
import com.minishopify.repository.ShopRepository;
import com.minishopify.repository.TagRepository;
import com.minishopify.repository.UserAccountRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

// Handles shop related work
@Service
public class ShopService {

    private final ShopRepository shopRepository;
    private final TagRepository tagRepository;
    private final UserAccountRepository userAccountRepository;

    public ShopService(ShopRepository shopRepository, TagRepository tagRepository,
                       UserAccountRepository userAccountRepository) {
        this.shopRepository = shopRepository;
        this.tagRepository = tagRepository;
        this.userAccountRepository = userAccountRepository;
    }

    // Creates a shop from the submitted form data, owned by the merchant with this username
    @Transactional
    public Shop createShop(ShopForm form, String ownerUsername) {
        UserAccount owner = userAccountRepository.findByUsername(ownerUsername.toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new IllegalStateException("No account for shop owner " + ownerUsername));

        String shopName = form.getName().trim();
        Shop shop = new Shop(shopName, form.getDescription(), owner);
        addTags(shop, form.getTags());
        return shopRepository.save(shop);
    }

    // Throws ShopNotFoundException (404) if the shop doesn't exist or NotShopOwnerException (403)
    // if this username doesn't own it.
    @Transactional(readOnly = true)
    public void checkOwner(Long shopId, String username) {
        UserAccount owner = getShop(shopId).getOwner();
        if (owner == null || !owner.getUsername().equals(username.toLowerCase(Locale.ROOT))) {
            throw new NotShopOwnerException(shopId);
        }
    }

    // Finds a shop by id or throws ShopNotFoundException
    @Transactional(readOnly = true)
    public Shop getShop(Long shopId) {
        return shopRepository.findById(shopId)
                .orElseThrow(() -> new ShopNotFoundException(shopId));
    }

    // The edit form pre-filled with the shop's info
    @Transactional(readOnly = true)
    public ShopForm getShopForm(Long shopId) {
        return toForm(getShop(shopId));
    }

    @Transactional(readOnly = true)
    public ShopDetails getShopDetails(Long shopId) {
        return toDetails(getShop(shopId));
    }

    // Returns false when the merchant saved without changing anything.
    @Transactional
    public boolean updateShop(Long shopId, ShopForm form) {
        Shop shop = getShop(shopId);
        ShopDetails before = toDetails(shop);

        shop.update(form.getName().trim(), form.getDescription());
        shop.clearTags();
        addTags(shop, form.getTags());

        return !sameDetails(before, toDetails(shop));
    }

    private static boolean sameDetails(ShopDetails a, ShopDetails b) {
        return a.getName().equals(b.getName())
                && Objects.toString(a.getDescription(), "").equals(Objects.toString(b.getDescription(), ""))
                && a.getTags().equals(b.getTags());
    }

    public boolean hasShops() {
        return shopRepository.count() > 0;
    }

    @Transactional(readOnly = true)
    public List<Shop> searchShops(String query) {
        String keyword = query.trim();
        Set<Shop> results = new LinkedHashSet<>(shopRepository.findByNameContainingIgnoreCase(keyword));
        results.addAll(shopRepository.findByTags_NameIgnoreCase(keyword));
        return sortedByName(results);
    }

    // What the home page shows. The search results if there is a search, otherwise the shops
    // with the tag, otherwise every shop.
    @Transactional(readOnly = true)
    public ShopListing findShops(String query, String tag) {

        if (query != null && !query.isBlank()) {
            return new ShopListing(toDetailsList(searchShops(query)), query.trim(), null);
        }

        String tagName = normalizeTag(tag);
        if (tagName != null) {
            List<Shop> taggedShops = shopRepository.findByTags_NameIgnoreCase(tagName);
            return new ShopListing(toDetailsList(sortedByName(taggedShops)), null, tagName);
        }

        return new ShopListing(toDetailsList(sortedByName(shopRepository.findAll())), null, null);
    }

    @Transactional(readOnly = true)
    public List<String> listTagNames() {
        return tagRepository.findNamesInUse();
    }

    private static List<Shop> sortedByName(Collection<Shop> shops) {
        List<Shop> sorted = new ArrayList<>(shops);
        sorted.sort(Comparator.comparing(Shop::getName, String.CASE_INSENSITIVE_ORDER));
        return sorted;
    }

    private static String normalizeTag(String tag) {
        if (tag == null) {
            return null;
        }
        String tagName = tag.trim().toLowerCase(Locale.ROOT);
        return tagName.isEmpty() ? null : tagName;
    }

    // Copies a shop into a form.
    private static ShopForm toForm(Shop shop) {
        ShopForm form = new ShopForm();
        form.setName(shop.getName());
        form.setDescription(shop.getDescription());
        form.setTags(sortedTagNames(shop));
        return form;
    }

    private static ShopDetails toDetails(Shop shop) {
        return new ShopDetails(shop.getId(), shop.getName(), shop.getDescription(), sortedTagNames(shop));
    }

    private static List<ShopDetails> toDetailsList(List<Shop> shops) {
        return shops.stream().map(ShopService::toDetails).toList();
    }

    private static List<String> sortedTagNames(Shop shop) {
        return shop.getTags().stream().map(Tag::getName).sorted().toList();
    }

    private void addTags(Shop shop, Iterable<String> submittedTags) {
        for (String tagName : normalizeTags(submittedTags)) {
            Tag tag = tagRepository.findByName(tagName)
                    .orElseGet(() -> tagRepository.save(new Tag(tagName)));
            shop.addTag(tag);
        }
    }

    private Set<String> normalizeTags(Iterable<String> submittedTags) {
        Set<String> normalizedTags = new LinkedHashSet<>();

        if (submittedTags == null) {
            return normalizedTags;
        }

        for (String submittedTag : submittedTags) {
            String tagName = normalizeTag(submittedTag);
            if (tagName != null) {
                normalizedTags.add(tagName);
            }
        }

        return normalizedTags;
    }

}
