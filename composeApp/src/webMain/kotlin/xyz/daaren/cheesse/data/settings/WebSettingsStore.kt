package xyz.daaren.cheesse.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.core.okio.WebLocalStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesSerializer

/** `createWithPath` would use the session storage, which is lost when the tab closes. */
fun webSettingsStore(name: String): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(storage = WebLocalStorage(PreferencesSerializer, name), corruptionHandler = resetCorruptSettings)
