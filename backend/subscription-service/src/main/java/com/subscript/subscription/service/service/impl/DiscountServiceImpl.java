package com.subscript.subscription.service.service.impl;

import com.subscript.subscription.service.service.interfaces.AuditLogService;
import com.subscript.subscription.service.service.interfaces.DiscountService;

import com.subscript.subscription.api.model.Discount;
import com.subscript.subscription.service.repository.DiscountRepository;
import com.subscript.subscription.service.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DiscountServiceImpl implements DiscountService {

    private final DiscountRepository discountRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;

    /** Resolve the acting user's id from the JWT (null if unresolved). */
    private Integer currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            return null;
        }
        return userRepository.findByEmail(auth.getName())
                .map(u -> u.getUserId())
                .orElse(null);
    }

    /** Best-effort audit — never let a logging failure break the coupon op. */
    private void audit(String action, Integer discountId, String description) {
        Integer userId = currentUserId();
        if (userId == null) {
            return;
        }
        try {
            auditLogService.log(userId, action, "COUPON", discountId, description);
        } catch (RuntimeException ignored) {
            // auditing is non-critical
        }
    }

    public Discount createDiscount(Discount discount) {
        if (discountRepository.findByCouponCode(discount.getCouponCode()).isPresent()) {
            throw new RuntimeException("Coupon code already exists: " + discount.getCouponCode());
        }
        Discount saved = discountRepository.save(discount);
        audit("COUPON_CREATED", saved.getDiscountId(), "Coupon created: " + saved.getCouponCode());
        return saved;
    }

    public List<Discount> getAllDiscounts() {
        return discountRepository.findAll();
    }

    public Discount getDiscountById(Integer id) {
        return discountRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Discount not found: " + id));
    }

    // Validate coupon — called at checkout
    public Discount validateCoupon(String couponCode) {
        Discount discount = discountRepository.findByCouponCodeAndIsActiveTrue(couponCode)
                .orElseThrow(() -> new RuntimeException("Invalid or expired coupon: " + couponCode));

        LocalDate today = LocalDate.now();
        if (today.isBefore(discount.getStartDate()) || today.isAfter(discount.getEndDate())) {
            throw new RuntimeException("Coupon is not valid today");
        }
        if (discount.getMaxUses() != null && discount.getCurrentUses() >= discount.getMaxUses()) {
            throw new RuntimeException("Coupon usage limit reached");
        }
        return discount;
    }

    public Discount updateDiscount(Integer id, Discount updated) {
        Discount existing = getDiscountById(id);
        if (updated.getDiscountValue() != null)
            existing.setDiscountValue(updated.getDiscountValue());
        if (updated.getEndDate() != null)
            existing.setEndDate(updated.getEndDate());
        if (updated.getMaxUses() != null)
            existing.setMaxUses(updated.getMaxUses());
        if (updated.getIsActive() != null)
            existing.setIsActive(updated.getIsActive());
        Discount saved = discountRepository.save(existing);
        audit("COUPON_UPDATED", saved.getDiscountId(), "Coupon updated: " + saved.getCouponCode());
        return saved;
    }

    public Discount activateDiscount(Integer id) {
        Discount discount = getDiscountById(id);
        discount.setIsActive(true);
        Discount saved = discountRepository.save(discount);
        audit("COUPON_ACTIVATED", saved.getDiscountId(), "Coupon activated: " + saved.getCouponCode());
        return saved;
    }

    public Discount deactivateDiscount(Integer id) {
        Discount discount = getDiscountById(id);
        discount.setIsActive(false);
        Discount saved = discountRepository.save(discount);
        audit("COUPON_DEACTIVATED", saved.getDiscountId(), "Coupon deactivated: " + saved.getCouponCode());
        return saved;
    }

    public void deleteDiscount(Integer id) {
        getDiscountById(id);
        discountRepository.deleteById(id);
    }
}







