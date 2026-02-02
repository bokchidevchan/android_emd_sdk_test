package io.github.bokchidevchan.edm.agent.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.bokchidevchan.edm.agent.manager.AppInstallManager
import io.github.bokchidevchan.edm.agent.manager.DevicePolicyController
import io.github.bokchidevchan.edm.agent.manager.MetricsCollector
import io.github.bokchidevchan.edm.agent.manager.SecurityPolicyManager
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AgentModule {

    @Provides
    @Singleton
    fun provideDevicePolicyController(
        @ApplicationContext context: Context
    ): DevicePolicyController {
        return DevicePolicyController(context)
    }

    @Provides
    @Singleton
    fun provideMetricsCollector(
        @ApplicationContext context: Context
    ): MetricsCollector {
        return MetricsCollector(context)
    }

    @Provides
    @Singleton
    fun provideSecurityPolicyManager(
        @ApplicationContext context: Context,
        devicePolicyController: DevicePolicyController
    ): SecurityPolicyManager {
        return SecurityPolicyManager(context, devicePolicyController)
    }

    @Provides
    @Singleton
    fun provideAppInstallManager(
        @ApplicationContext context: Context,
        devicePolicyController: DevicePolicyController
    ): AppInstallManager {
        return AppInstallManager(context, devicePolicyController)
    }
}
