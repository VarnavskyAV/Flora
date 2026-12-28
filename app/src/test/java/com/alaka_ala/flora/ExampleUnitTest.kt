package com.alaka_ala.flora

import com.alaka_ala.flora.data.network.cdn.collapse.CollapseRepository
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import okhttp3.internal.wait
import org.junit.Test

import org.junit.Assert.*

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        testGetDataSource()


    }


    @Test
    fun testGetDataSource() = runBlocking {
        val rep = CollapseRepository()
        val result = rep.getDataSource("404900")
        println(result.toString())
        // Здесь можно добавить assert
    }


}