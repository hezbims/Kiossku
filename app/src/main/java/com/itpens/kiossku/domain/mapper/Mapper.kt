package com.itpens.kiossku.domain.mapper

@Deprecated("This mapper is deprecated. Please use extension function or factory method instead.")
interface Mapper <DataModel , DomainModel> {
    fun from(data : DataModel) : DomainModel
}
