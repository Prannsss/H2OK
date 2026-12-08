package com.h2ok.prannsss.app.di;

import com.h2ok.prannsss.app.data.firebase.FirebaseAuthRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreAddressRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreCatalogRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreCustomerRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreDeviceRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreExpenseRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreInventoryRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreMaintenanceRepository;
import com.h2ok.prannsss.app.data.firebase.PresetSeedMarker;
import com.h2ok.prannsss.app.data.firebase.SharedPreferencesDeviceIdProvider;
import com.h2ok.prannsss.app.data.firebase.SharedPreferencesPresetSeedMarker;
import com.h2ok.prannsss.app.data.firebase.FirestoreNotificationPrefsMirror;
import com.h2ok.prannsss.app.data.firebase.FirestoreNotificationRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreOrderRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreScheduleRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreStationRepository;
import com.h2ok.prannsss.app.data.firebase.FirestoreUserRepository;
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

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

import javax.inject.Singleton;

/** Binds repository interfaces to their Firebase implementations. */
@Module
@InstallIn(SingletonComponent.class)
public abstract class RepositoryModule {

    /** Binds auth. */
    @Binds
    @Singleton
    abstract AuthRepository bindAuth(FirebaseAuthRepository impl);

    /** Binds users. */
    @Binds
    @Singleton
    abstract UserRepository bindUser(FirestoreUserRepository impl);

    /** Binds addresses. */
    @Binds
    @Singleton
    abstract AddressRepository bindAddress(FirestoreAddressRepository impl);

    /** Binds station. */
    @Binds
    @Singleton
    abstract StationRepository bindStation(FirestoreStationRepository impl);

    /** Binds the catalog. */
    @Binds
    @Singleton
    abstract CatalogRepository bindCatalog(FirestoreCatalogRepository impl);

    /** Binds inventory. */
    @Binds
    @Singleton
    abstract InventoryRepository bindInventory(FirestoreInventoryRepository impl);

    /** Binds orders and counter sales. */
    @Binds
    @Singleton
    abstract OrderRepository bindOrder(FirestoreOrderRepository impl);

    /** Binds the buyer's notification inbox. */
    @Binds
    @Singleton
    abstract NotificationRepository bindNotification(FirestoreNotificationRepository impl);

    /** Binds customers. */
    @Binds
    @Singleton
    abstract CustomerRepository bindCustomer(FirestoreCustomerRepository impl);

    /** Binds repeating-order schedules. */
    @Binds
    @Singleton
    abstract ScheduleRepository bindSchedule(FirestoreScheduleRepository impl);

    /** Binds the owner's expenses. */
    @Binds
    @Singleton
    abstract ExpenseRepository bindExpense(FirestoreExpenseRepository impl);

    /** Binds the maintenance tasks. */
    @Binds
    @Singleton
    abstract MaintenanceRepository bindMaintenance(FirestoreMaintenanceRepository impl);

    /** Binds the push registrations of this phone. */
    @Binds
    @Singleton
    abstract DeviceRepository bindDevice(FirestoreDeviceRepository impl);

    /** Binds the stable id of this app install. */
    @Binds
    @Singleton
    abstract DeviceIdProvider bindDeviceId(SharedPreferencesDeviceIdProvider impl);

    /** Binds the copy of the notification switches on the user's profile. */
    @Binds
    @Singleton
    abstract NotificationPrefsMirror bindPrefsMirror(FirestoreNotificationPrefsMirror impl);

    /** Remembers that the starting maintenance tasks were added on this phone. */
    @Binds
    @Singleton
    abstract PresetSeedMarker bindPresetSeedMarker(SharedPreferencesPresetSeedMarker impl);
}
