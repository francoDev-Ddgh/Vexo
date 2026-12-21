package io.github.francodev_ddgh.vexo.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.github.francodev_ddgh.vexo.ui.home.HomeViewModel
import io.github.francodev_ddgh.vexo.ui.library.LibraryViewModel
import io.github.francodev_ddgh.vexo.ui.search.SearchViewModel
import io.github.francodev_ddgh.vexo.ui.update.UpdateViewModel

class VexoViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(container) as T
        modelClass.isAssignableFrom(SearchViewModel::class.java) -> SearchViewModel(container) as T
        modelClass.isAssignableFrom(LibraryViewModel::class.java) -> LibraryViewModel(container) as T
        modelClass.isAssignableFrom(UpdateViewModel::class.java) -> UpdateViewModel(container) as T
        else -> error("ViewModel no soportado: ${modelClass.name}")
    }
}
