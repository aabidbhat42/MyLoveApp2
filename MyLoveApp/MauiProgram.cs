using CommunityToolkit.Mvvm;
using Microsoft.Maui.LifecycleEvents;
using MyLoveApp.Data;
using MyLoveApp.Models;
using MyLoveApp.Services;
using MyLoveApp.ViewModels;
using MyLoveApp.Views;

namespace MyLoveApp;

public static class MauiProgram
{
    public static MauiApp CreateMauiApp()
    {
        var builder = MauiApp.CreateBuilder();
        builder
            .UseMauiApp<App>();

        // ViewModels
        builder.Services.AddTransient<HomeViewModel>();
        builder.Services.AddTransient<IslamViewModel>();
        builder.Services.AddTransient<MoodViewModel>();
        builder.Services.AddTransient<PhotosViewModel>();
        builder.Services.AddTransient<SettingsViewModel>();
        builder.Services.AddTransient<WelcomeViewModel>();

        // Services
        builder.Services.AddSingleton<NotificationService>();
        builder.Services.AddSingleton<PrayerTimeService>();
        builder.Services.AddSingleton<MoodAIService>();
        builder.Services.AddSingleton<CycleTrackerService>();
        builder.Services.AddSingleton<PhotoService>();
        builder.Services.AddSingleton<SpecialDateService>();

        // Data
        builder.Services.AddSingleton<DatabaseService>();
        builder.Services.AddSingleton<Repository<MoodEntry>>();
        builder.Services.AddSingleton<Repository<CycleData>>();
        builder.Services.AddSingleton<Repository<MemoryPhoto>>();
        builder.Services.AddSingleton<Repository<UserPreferences>>();

        // Pages
        builder.Services.AddTransient<HomePage>();
        builder.Services.AddTransient<IslamPage>();
        builder.Services.AddTransient<MoodPage>();
        builder.Services.AddTransient<PhotosPage>();
        builder.Services.AddTransient<SettingsPage>();
        builder.Services.AddTransient<WelcomePage>();

        return builder.Build();
    }
}


