package com.github.nikhiljain06.agenticpluginintellij

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.Task
import com.intellij.openapi.ui.Messages
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class RunCommandAction : AnAction("Run Agentic QA") {
  override fun actionPerformed(event: AnActionEvent) {
    val prdUrl = Messages.showInputDialog(
      event.project,
      "Enter the PRD Google Doc URL:",
      "PRD Input",
      Messages.getQuestionIcon()
    )
    if (prdUrl.isNullOrBlank()) return // User cancelled

    val erdUrl = Messages.showInputDialog(
      event.project,
      "Enter the ERD Google Doc URL:",
      "ERD Input",
      Messages.getQuestionIcon()
    )
    if (erdUrl.isNullOrBlank()) return // User cancelled

    if (prdUrl == null || erdUrl == null) {
      Messages.showErrorDialog(event.project, "Invalid Google Doc URL provided. Please check both URLs.", "Input Error")
      return
    }

    val messageText =
      "Generate a test suite for the code changes in the repository located at '/Users/nikhil.jain/IdeaProjects/partload'. Also, use the Engineering Requirement Document from the Google Doc with the URL '$erdUrl' for additional context."

    object : Task.Backgroundable(event.project, "Making API Call", true) {
      override fun run(indicator: ProgressIndicator) {
        indicator.isIndeterminate = true
        indicator.text = "Sending API request..."

        var responseCode = -1
        var errorResponse = ""

        try {
          val url = URL("http://localhost:8000/run")
          val connection = url.openConnection() as HttpURLConnection
          connection.requestMethod = "POST"
          connection.doOutput = true
          connection.setRequestProperty("Content-Type", "application/json")
          connection.setRequestProperty("Accept", "application/json")

          val jsonPayload = """
                    {
                        "app_name": "multi_tool_agent",
                        "user_id": "8982114467",
                        "session_id": "session_1235",
                        "new_message": {
                            "role": "user",
                            "parts": [
                                {
                                    "text": "${messageText.replace("\"", "\\\"")}"
                                }
                            ]
                        },
                        "streaming": false
                    }
                    """.trimIndent()

          OutputStreamWriter(connection.outputStream, "UTF-8").use { writer ->
            writer.write(jsonPayload)
          }

          responseCode = connection.responseCode
          if (responseCode != HttpURLConnection.HTTP_OK) {
            connection.errorStream?.let {
              errorResponse = BufferedReader(InputStreamReader(it, "UTF-8")).use { reader -> reader.readText() }
            }
          }

        } catch (e: Exception) {
          ApplicationManager.getApplication().invokeLater {
            Messages.showErrorDialog(project, "Failed to make API call: ${e.message}", "Error")
          }
          return
        }

        ApplicationManager.getApplication().invokeLater {
          if (responseCode == HttpURLConnection.HTTP_OK) {
            Messages.showInfoMessage(project, "API repot have been generated", "Success")
          } else {
            Messages.showErrorDialog(
              project,
              "API call failed. Status: $responseCode\n$errorResponse",
              "API Error"
            )
          }
        }
      }
    }.queue()
  }

  override fun update(e: AnActionEvent) {
    // Enable the action only if a project is open
    e.presentation.isEnabled = e.project != null
  }
}
