package com.h2ok.prannsss.app.ui.common.settings;

import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.LifecycleOwner;

import com.h2ok.prannsss.app.databinding.FragmentNotificationSettingsBinding;
import com.h2ok.prannsss.app.notifications.EmailType;
import com.h2ok.prannsss.app.notifications.NotificationSettings;
import com.h2ok.prannsss.app.notifications.NotificationType;
import com.h2ok.prannsss.app.ui.components.SwitchRowView;

import java.util.Objects;

/**
 * Wires the Notifications screen: shows the master switch and the kinds of the person's role, keeps them
 * in step with the saved choices and greys the kind switches while the master is off. A plain
 * binder, so the screen can also be previewed without a fragment.
 */
public final class NotificationSettingsScreen {

    private NotificationSettingsScreen() {
    }

    /**
     * Binds the screen.
     *
     * @param binding the inflated layout, required
     * @param viewModel the switches, required
     * @param owner the lifecycle the observers follow, required
     * @param audience whose kinds to show, required
     * @param onOpenSystemSettings runs when the "System notification settings" row is tapped, required
     */
    public static void bind(@NonNull FragmentNotificationSettingsBinding binding,
            @NonNull NotificationSettingsViewModel viewModel, @NonNull LifecycleOwner owner,
            @NonNull NotificationType.Audience audience, @NonNull Runnable onOpenSystemSettings) {
        Objects.requireNonNull(binding, "binding");
        Objects.requireNonNull(viewModel, "viewModel");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(audience, "audience");
        Objects.requireNonNull(onOpenSystemSettings, "onOpenSystemSettings");
        SwitchRowView[] rows = new SwitchRowView[NotificationType.values().length];
        rows[NotificationType.NEW_ORDERS.ordinal()] = binding.notificationNewOrdersRow;
        rows[NotificationType.LOW_STOCK.ordinal()] = binding.notificationLowStockRow;
        rows[NotificationType.MAINTENANCE.ordinal()] = binding.notificationMaintenanceRow;
        rows[NotificationType.ORDER_UPDATES.ordinal()] = binding.notificationOrderUpdatesRow;
        rows[NotificationType.DELIVERY_REMINDERS.ordinal()] = binding.notificationDeliveryRemindersRow;
        for (NotificationType type : NotificationType.values()) {
            SwitchRowView row = rows[type.ordinal()];
            row.setVisibility(type.getAudience() == audience ? View.VISIBLE : View.GONE);
            row.setOnSwitchChangeListener((view, checked) -> viewModel.setTypeEnabled(type, checked));
        }
        boolean isOwner = audience == NotificationType.Audience.OWNER;
        binding.notificationLiveGroup.setVisibility(isOwner ? View.VISIBLE : View.GONE);
        // Owners get no email (the push message covers them); buyers choose which emails they get.
        binding.notificationEmailGroup.setVisibility(isOwner ? View.GONE : View.VISIBLE);
        binding.notificationLiveRow.setOnSwitchChangeListener(
                (view, checked) -> viewModel.setLiveEnabled(checked));
        binding.notificationEmailOnTheWayRow.setOnSwitchChangeListener(
                (view, checked) -> viewModel.setEmailEnabled(EmailType.ON_THE_WAY, checked));
        binding.notificationEmailDeliveredRow.setOnSwitchChangeListener(
                (view, checked) -> viewModel.setEmailEnabled(EmailType.DELIVERED, checked));
        viewModel.getLiveEnabled().observe(owner, enabled ->
                binding.notificationLiveRow.setSwitchChecked(Boolean.TRUE.equals(enabled)));
        binding.notificationMasterRow.setOnSwitchChangeListener(
                (view, checked) -> viewModel.setMasterEnabled(checked));
        binding.notificationSystemRow.setOnClickListener(v -> onOpenSystemSettings.run());
        viewModel.getSettings().observe(owner, settings -> render(binding, rows, settings));
    }

    private static void render(FragmentNotificationSettingsBinding binding, SwitchRowView[] rows,
            NotificationSettings settings) {
        binding.notificationMasterRow.setSwitchChecked(settings.isMasterEnabled());
        for (NotificationType type : NotificationType.values()) {
            SwitchRowView row = rows[type.ordinal()];
            row.setSwitchChecked(settings.isTypeEnabled(type));
            row.setEnabled(settings.isMasterEnabled());
        }
        // Emails are independent of the master switch: they are never greyed by it.
        binding.notificationEmailOnTheWayRow.setSwitchChecked(settings.isEmailEnabled(EmailType.ON_THE_WAY));
        binding.notificationEmailDeliveredRow.setSwitchChecked(settings.isEmailEnabled(EmailType.DELIVERED));
    }
}
