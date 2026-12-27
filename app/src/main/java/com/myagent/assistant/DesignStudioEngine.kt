package com.myagent.assistant

import org.json.JSONArray
import org.json.JSONObject

data class DesignLayer(val type: String, val text: String, val x: Float, val y: Float, val width: Float, val height: Float)
data class DesignDocument(val id: String, val title: String, val width: Int, val height: Int, val background: String, val layers: List<DesignLayer>)

/** Offline, editable design-document generator. Rendering/export UI can build on this schema. */
object DesignStudioEngine {
    fun templates(): List<DesignDocument> = listOf(
        DesignDocument("social-square", "Social Media Post", 1080, 1080, "#101827", listOf(
            DesignLayer("text", "YOUR BIG IDEA", 72f, 300f, 936f, 130f),
            DesignLayer("text", "Add a short supporting message here", 72f, 470f, 850f, 160f),
            DesignLayer("text", "@YOURBRAND", 72f, 920f, 400f, 60f)
        )),
        DesignDocument("story", "Vertical Story", 1080, 1920, "#172554", listOf(
            DesignLayer("text", "A MOMENT WORTH SHARING", 72f, 550f, 936f, 200f),
            DesignLayer("text", "Add your story", 72f, 790f, 850f, 150f)
        )),
        DesignDocument("poster", "Event Poster", 1080, 1350, "#18181B", listOf(
            DesignLayer("text", "EVENT TITLE", 70f, 250f, 940f, 180f),
            DesignLayer("text", "DATE • TIME • LOCATION", 70f, 950f, 940f, 90f)
        ))
    )

    fun toJson(document: DesignDocument): String {
        require(DesignDocumentPolicy.isValid(document)) {
            "Design document-এর canvas, background বা layer তথ্য বৈধ নয়।"
        }
        val layers = JSONArray()
        document.layers.forEach { layer ->
            layers.put(JSONObject().put("type", layer.type).put("text", layer.text)
                .put("x", layer.x).put("y", layer.y).put("width", layer.width).put("height", layer.height))
        }
        return JSONObject().put("schema", "my-ai-design-v1").put("id", document.id)
            .put("title", document.title).put("width", document.width).put("height", document.height)
            .put("background", document.background).put("layers", layers).toString(2)
    }
}
