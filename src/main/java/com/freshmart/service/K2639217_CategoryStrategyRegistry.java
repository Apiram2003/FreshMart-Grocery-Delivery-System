package com.freshmart.service;

import com.freshmart.model.K2639217_Category;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Registry and lookup selector for category-specific {@link K2639217_CategoryBillingStrategy}
 * implementations (M05). Normalizes category prefixes case-insensitively using {@link Locale#ROOT}.
 */
public class K2639217_CategoryStrategyRegistry {

    private final Map<String, K2639217_CategoryBillingStrategy> strategies = new LinkedHashMap<>();
    private final K2639217_CategoryBillingStrategy defaultStrategy;

    public K2639217_CategoryStrategyRegistry() {
        this(new K2639217_DefaultCategoryBillingStrategy());
    }

    public K2639217_CategoryStrategyRegistry(K2639217_CategoryBillingStrategy defaultStrategy) {
        this.defaultStrategy = Objects.requireNonNull(defaultStrategy, "Default category strategy must not be null.");
        String defPrefix = defaultStrategy.getSupportedCategoryPrefix();
        if (defPrefix == null || defPrefix.isBlank()) {
            throw new IllegalArgumentException("Default strategy supported prefix must not be blank.");
        }
        String normalizedDefault = defPrefix.trim().toUpperCase(Locale.ROOT);
        if (!K2639217_AbstractCategoryBillingStrategy.WILDCARD_PREFIX.equals(normalizedDefault)) {
            throw new IllegalArgumentException("Default strategy must declare wildcard prefix '*'.");
        }
    }

    public static K2639217_CategoryStrategyRegistry createDefault() {
        K2639217_CategoryStrategyRegistry registry = new K2639217_CategoryStrategyRegistry();
        registry.registerStrategy(K2639217_VegetableBillingStrategy.CATEGORY_PREFIX, new K2639217_VegetableBillingStrategy());
        registry.registerStrategy(K2639217_FruitBillingStrategy.CATEGORY_PREFIX, new K2639217_FruitBillingStrategy());
        registry.registerStrategy(K2639217_DairyBillingStrategy.CATEGORY_PREFIX, new K2639217_DairyBillingStrategy());
        registry.registerStrategy(K2639217_HouseholdBillingStrategy.CATEGORY_PREFIX, new K2639217_HouseholdBillingStrategy());
        return registry;
    }

    public void registerStrategy(String categoryPrefix, K2639217_CategoryBillingStrategy strategy) {
        String normalized = normalizePrefix(categoryPrefix);
        validateStrategyRegistration(normalized, strategy);
        if (strategies.containsKey(normalized)) {
            throw new IllegalStateException("Duplicate strategy registration for category prefix: " + normalized);
        }
        strategies.put(normalized, strategy);
    }

    public void replaceStrategy(String categoryPrefix, K2639217_CategoryBillingStrategy strategy) {
        String normalized = normalizePrefix(categoryPrefix);
        validateStrategyRegistration(normalized, strategy);
        strategies.put(normalized, strategy);
    }

    public K2639217_CategoryBillingStrategy getStrategy(K2639217_Category category) {
        if (category == null) {
            throw new IllegalArgumentException("Category must not be null.");
        }
        String normalized = normalizePrefix(category.getCodePrefix());
        return strategies.getOrDefault(normalized, defaultStrategy);
    }

    public Map<String, K2639217_CategoryBillingStrategy> getRegisteredStrategies() {
        return Collections.unmodifiableMap(strategies);
    }

    public K2639217_CategoryBillingStrategy getDefaultStrategy() {
        return defaultStrategy;
    }

    private static String normalizePrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            throw new IllegalArgumentException("Category prefix must not be blank.");
        }
        return prefix.trim().toUpperCase(Locale.ROOT);
    }

    private static void validateStrategyRegistration(String normalizedPrefix,
                                                     K2639217_CategoryBillingStrategy strategy) {
        Objects.requireNonNull(strategy, "Category billing strategy must not be null.");
        if (K2639217_AbstractCategoryBillingStrategy.WILDCARD_PREFIX.equals(normalizedPrefix)) {
            throw new IllegalArgumentException("Wildcard prefix '*' cannot be registered as a specific category.");
        }
        String supported = strategy.getSupportedCategoryPrefix();
        if (supported == null || supported.isBlank()) {
            throw new IllegalArgumentException("Strategy supported prefix must not be blank.");
        }
        String normalizedSupported = supported.trim().toUpperCase(Locale.ROOT);
        if (!K2639217_AbstractCategoryBillingStrategy.WILDCARD_PREFIX.equals(normalizedSupported)
                && !normalizedPrefix.equals(normalizedSupported)) {
            throw new IllegalArgumentException("Incompatible strategy prefix '" + normalizedSupported
                    + "' for registration under '" + normalizedPrefix + "'.");
        }
    }
}
