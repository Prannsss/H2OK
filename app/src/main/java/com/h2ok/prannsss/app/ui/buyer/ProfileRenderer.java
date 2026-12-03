package com.h2ok.prannsss.app.ui.buyer;

import android.content.Context;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;
import com.h2ok.prannsss.app.R;
import com.h2ok.prannsss.app.core.PesoFormatter;
import com.h2ok.prannsss.app.databinding.FragmentBuyerProfileBinding;
import com.h2ok.prannsss.app.domain.customer.CreditStatus;
import com.h2ok.prannsss.app.domain.model.Address;
import com.h2ok.prannsss.app.domain.model.PhoneNumber;
import com.h2ok.prannsss.app.domain.model.UserProfile;
import com.h2ok.prannsss.app.ui.buyer.credit.BuyerCreditSummary;
import com.h2ok.prannsss.app.ui.components.StatusChip;
import com.h2ok.prannsss.app.ui.motion.CountUpAnimator;
import com.h2ok.prannsss.app.ui.motion.MeterAnimator;

import java.util.List;
import java.util.Objects;

/** Draws profile data onto the Profile layout. Shared by the screen and the design previews. */
public final class ProfileRenderer {

    private static final int PERCENT_FULL = 100;

    private ProfileRenderer() {
    }

    /**
     * Shows the header and the detail fields.
     *
     * @param binding the Profile layout
     * @param profile the profile to show
     */
    public static void renderProfile(@NonNull FragmentBuyerProfileBinding binding,
            @NonNull UserProfile profile) {
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(profile, "profile");
        binding.profileAvatar.setName(profile.getFullName());
        binding.profileName.setText(profile.getFullName());
        binding.profileEmail.setText(profile.getEmail());
        binding.profileEmailField.setText(profile.getEmail());
        if (!binding.profileNameField.isEditing()) {
            binding.profileNameField.setValue(profile.getFullName());
        }
        if (!binding.profileMobileField.isEditing()) {
            PhoneNumber mobile = profile.getMobile();
            binding.profileMobileField.setValue(mobile == null ? "" : mobile.display());
        }
    }

    /**
     * Shows the read-only Utang and Station gallons cards, or hides them.
     *
     * @param binding the Profile layout
     * @param summary what the station holds for this buyer, or null to hide both cards
     */
    public static void renderCredit(@NonNull FragmentBuyerProfileBinding binding,
            @Nullable BuyerCreditSummary summary) {
        Objects.requireNonNull(binding, "binding");
        Context context = binding.getRoot().getContext();
        boolean utang = summary != null && summary.isUtangVisible();
        binding.profileUtangCard.setVisibility(utang ? View.VISIBLE : View.GONE);
        if (utang) {
            renderUtang(binding, context, summary);
        }
        boolean gallons = summary != null && summary.isGallonsVisible();
        binding.profileGallonsCard.setVisibility(gallons ? View.VISIBLE : View.GONE);
        if (gallons) {
            String line = context.getString(R.string.buyer_credit_gallons_line,
                    summary.getGallonsHeld(), PesoFormatter.format(summary.getDepositHeldCentavos()));
            binding.profileGallonsSummary.setText(line);
            binding.profileGallonsCard.setContentDescription(context.getString(
                    R.string.buyer_credit_gallons_card_description, line));
        }
    }

    private static void renderUtang(FragmentBuyerProfileBinding binding, Context context,
            BuyerCreditSummary summary) {
        String line = utangLine(context, summary, summary.getOwedCentavos());
        // The owed amount counts up inside the sentence; the card is read with the final line.
        CountUpAnimator.animateMoneyIn(binding.profileUtangSummary, summary.getOwedCentavos(), true,
                amount -> utangLine(context, summary, amount), amount -> line);
        binding.profileUtangCard.setContentDescription(
                context.getString(R.string.buyer_credit_utang_card_description, line));
        boolean showBar = summary.isCreditEnabled();
        binding.profileUtangProgress.setVisibility(showBar ? View.VISIBLE : View.GONE);
        MeterAnimator.animateTo(binding.profileUtangProgress,
                Math.min(summary.getPercentUsed(), PERCENT_FULL));
        binding.profileUtangProgress.setContentDescription(context.getString(
                R.string.buyer_credit_utang_percent, summary.getPercentUsed()));
        boolean hot = summary.getStatus() == CreditStatus.LIMIT;
        binding.profileUtangProgress.setIndicatorColor(MaterialColors.getColor(binding.getRoot(),
                hot ? androidx.appcompat.R.attr.colorError : androidx.appcompat.R.attr.colorPrimary));
        renderChip(binding.profileUtangChip, summary.getStatus());
    }

    private static String utangLine(Context context, BuyerCreditSummary summary, long owedCentavos) {
        String owed = PesoFormatter.format(owedCentavos);
        return summary.isCreditEnabled()
                ? context.getString(R.string.buyer_credit_utang_summary, owed,
                        PesoFormatter.format(summary.getLimitCentavos()))
                : context.getString(R.string.buyer_credit_utang_owed_only, owed);
    }

    private static void renderChip(StatusChip chip, CreditStatus status) {
        switch (status) {
            case NEAR:
                showChip(chip, R.string.buyer_credit_status_near, StatusChip.Tone.WARNING);
                break;
            case LIMIT:
                showChip(chip, R.string.buyer_credit_status_limit, StatusChip.Tone.ERROR);
                break;
            case CLOSED:
                showChip(chip, R.string.buyer_credit_status_closed, StatusChip.Tone.SUCCESS);
                break;
            case OFF:
                showChip(chip, R.string.buyer_credit_status_off, StatusChip.Tone.NEUTRAL);
                break;
            default:
                chip.setVisibility(View.GONE);
                break;
        }
    }

    private static void showChip(StatusChip chip, int label, StatusChip.Tone tone) {
        chip.setText(label);
        chip.setTone(tone);
        chip.setVisibility(View.VISIBLE);
    }

    /**
     * Shows the address cards, or the empty message when there are none.
     *
     * @param binding the Profile layout
     * @param adapter the adapter of the address list
     * @param addresses the addresses, default first
     */
    public static void renderAddresses(@NonNull FragmentBuyerProfileBinding binding,
            @NonNull AddressAdapter adapter, @NonNull List<Address> addresses) {
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(adapter, "adapter");
        Objects.requireNonNull(addresses, "addresses");
        adapter.submitList(List.copyOf(addresses));
        binding.profileAddressesEmpty.setVisibility(addresses.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
