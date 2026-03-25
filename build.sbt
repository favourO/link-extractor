ThisBuild / scalaVersion := "3.8.2"
ThisBuild / organization := "com.example"
ThisBuild / version := "0.1.0"

lazy val root = (project in file("."))
  .settings(
    name := "link-extractor"
  )
