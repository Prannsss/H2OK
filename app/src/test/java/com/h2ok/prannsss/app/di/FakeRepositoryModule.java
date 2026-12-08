package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.data.fake.FakeAddressRepository;
import com.h2ok.prannsss.app.data.fake.FakeAuthRepository;
import com.h2ok.prannsss.app.data.fake.FakeCatalogRepository;
import com.h2ok.prannsss.app.data.fake.FakeCustomerRepository;
import com.h2ok.prannsss.app.data.fake.FakeDeviceIdProvider;
import com.h2ok.prannsss.app.data.fake.FakeDeviceRepository;
import com.h2ok.prannsss.app.data.fake.FakeExpenseRepository;
import com.h2ok.prannsss.app.data.fake.FakeInventoryRepository;
import com.h2ok.prannsss.app.data.fake.FakeMaintenanceRepository;
import com.h2ok.prannsss.app.data.fake.FakeNotificationPrefsMirror;
import com.h2ok.prannsss.app.data.fake.FakeNotificationRepository;
import com.h2ok.prannsss.app.data.fake.FakeOrderRepository;
import com.h2ok.prannsss.app.data.fake.FakeScheduleRepository;
import com.h2ok.prannsss.app.data.fake.FakeStationRepository;
import com.h2ok.prannsss.app.data.fake.FakeUserRepository;
import com.h2ok.prannsss.app.data.repo.AddressRepository;
import com.h2ok.prannsss.app.data.repo.AuthRepository;
import com.h2ok.prannsss.app.data.repo.CatalogRepository;
import com.h2ok.prannsss.app.data.repo.CustomerRepository;
import com.h2ok.prannsss.app.data.repo.DeviceIdProvider;
import com.h2ok.prannsss.app.data.repo.DeviceRepository;
import com.h2ok.prannsss.app.data.repo.ExpenseRepository;
import com.h2ok.prannsss.app.data.repo.InventoryRepository;
import com.h2ok.prannsss.app.data.repo.MaintenanceRepository;
import com.h2ok.prannsss.app.data.repo.NotificationPrefsMirror;
import com.h2ok.prannsss.app.data.repo.NotificationRepository;
import com.h2ok.prannsss.app.data.repo.OrderRepository;
import com.h2ok.prannsss.app.data.repo.ScheduleRepository;
import com.h2ok.prannsss.app.data.repo.StationRepository;
import com.h2ok.prannsss.app.data.repo.UserRepository;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.components.SingletonComponent;
import dagger.hilt.testing.TestInstallIn;

import javax.inject.Singleton;

/**
 * Replaces the Firebase repositories with in-memory fakes in Hilt tests, so screens that start the
 * real activity (shell previews) never touch Firebase.
 */
@Module
@TestInstallIn(components = SingletonComponent.class, replaces = RepositoryModule.class)
public final class FakeRepositoryModule {

    private FakeRepositoryModule() {
    }

    @Provides
    @Singleton
    static AuthRepository provideAuth() {
        return new FakeAuthRepository();
    }

    @Provides
    @Singleton
    static UserRepository provideUser() {
        return new FakeUserRepository();
    }

    @Provides
    @Singleton
    static AddressRepository provideAddress() {
        return new FakeAddressRepository();
    }

    @Provides
    @Singleton
    static StationRepository provideStation() {
        return new FakeStationRepository();
    }

    @Provides
    @Singleton
    static CatalogRepository provideCatalog() {
        return new FakeCatalogRepository();
    }

    @Provides
    @Singleton
    static InventoryRepository provideInventory() {
        return new FakeInventoryRepository();
    }

    @Provides
    @Singleton
    static OrderRepository provideOrder(FakeNotificationRepository notifications,
            FakeCustomerRepository customers) {
        FakeOrderRepository orders = new FakeOrderRepository();
        orders.linkNotifications(notifications);
        orders.link(null, customers);
        return orders;
    }

    @Provides
    @Singleton
    static FakeNotificationRepository provideFakeNotification() {
        return new FakeNotificationRepository();
    }

    @Provides
    @Singleton
    static NotificationRepository provideNotification(FakeNotificationRepository fake) {
        return fake;
    }

    @Provides
    @Singleton
    static FakeCustomerRepository provideFakeCustomer() {
        return new FakeCustomerRepository();
    }

    @Provides
    @Singleton
    static CustomerRepository provideCustomer(FakeCustomerRepository fake) {
        return fake;
    }

    @Provides
    @Singleton
    static ScheduleRepository provideSchedule(FakeNotificationRepository notifications) {
        FakeScheduleRepository schedules = new FakeScheduleRepository();
        schedules.linkNotifications(notifications);
        return schedules;
    }

    @Provides
    @Singleton
    static ExpenseRepository provideExpense() {
        return new FakeExpenseRepository();
    }

    @Provides
    @Singleton
    static MaintenanceRepository provideMaintenance() {
        return new FakeMaintenanceRepository();
    }

    @Provides
    @Singleton
    static DeviceRepository provideDevice() {
        return new FakeDeviceRepository();
    }

    @Provides
    @Singleton
    static DeviceIdProvider provideDeviceId() {
        return new FakeDeviceIdProvider();
    }

    @Provides
    @Singleton
    static NotificationPrefsMirror providePrefsMirror() {
        return new FakeNotificationPrefsMirror();
    }
}
