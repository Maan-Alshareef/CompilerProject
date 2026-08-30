from flask import Flask
from missing_module import unavailable

app = Flask(__name__)
values = [10, 20]
bad_index = values[55]
settings = {"theme": "dark", "theme": "light"}
bad_key = settings["language"]

settings = {
    "theme": "dark",
    "language": "en",
    "theme": "light",
    "language": "ar"
}



def calculate(value):
    return unknown_total

@app.route("/duplicate")
def first_route():
    return "first"

@app.route("/duplicate")
def second_route():
    return "second"
