package com.example.myloveapp.data.database

/** Adds a nullable label. It does not rewrite or delete existing symptom rows. */
internal const val SYMPTOM_CUSTOM_LABEL_MIGRATION_SQL =
    "ALTER TABLE symptoms ADD COLUMN customLabel TEXT"
