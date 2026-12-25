@echo off
:: best double pass lossless png compression (as of 2026/12/25)
oxipng -o max -sr "%~dp0src\main\resources\assets" && oxipng -o max -sr --zopfli "%~dp0src\main\resources\assets"
