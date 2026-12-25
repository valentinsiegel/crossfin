package dev.naison.crossfin.ui.search

import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Page
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.core.SearchRepository
import kotlinx.coroutines.CompletableDeferred

/** [SearchRepository] whose calls wait until the test answers them. */
class FakeSearch : SearchRepository {
    val calls = mutableListOf<Pair<String, SearchKind>>()
    private val waiting =
        mutableListOf<Pair<Pair<String, SearchKind>, CompletableDeferred<Outcome<Page<Item>>>>>()

    override suspend fun search(text: String, kind: SearchKind, limit: Int): Outcome<Page<Item>> {
        calls += text to kind
        val answer = CompletableDeferred<Outcome<Page<Item>>>()
        waiting += (text to kind) to answer
        return answer.await()
    }

    /** Answers the calls waiting for [text], for every kind. */
    fun reply(text: String, answer: (SearchKind) -> Outcome<Page<Item>>) {
        waiting.removeAll { (call, deferred) ->
            (call.first == text).also { if (it) deferred.complete(answer(call.second)) }
        }
    }
}
