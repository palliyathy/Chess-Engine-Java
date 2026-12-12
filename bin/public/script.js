let board = document.getElementById("board");
let statusBar = document.getElementById("statusBar");

const pieceImages = {
    1: "images/wP.png", 2: "images/wN.png", 3: "images/wB.png",
    4: "images/wR.png", 5: "images/wQ.png", 6: "images/wK.png",
    7: "images/bP.png", 8: "images/bN.png", 9: "images/bB.png",
    10: "images/bR.png", 11: "images/bQ.png", 12: "images/bK.png"
}

let squareDivs = [];
let selectedSquare = null;
let currentLegalMoves = [];
let moveTable = document.getElementById("moveTable");
let currentRow = null;
let moveNumber = 1;
let selectedIsWhite = null;
let onePlayerToggle = document.getElementById("onePlayerToggle");
let modeLabel = document.getElementById("modeLabel");
let colorChoice = document.getElementById("colorChoice");
let colorRadios = document.querySelectorAll('input[name="humanColor"]');
let colorLocked = false;
let boardFlipped = false;
let flipBoardButton = document.getElementById("flipBoardButton");
let autoFlipContainer = document.getElementById("autoFlipContainer");
let moveList = document.getElementById("moveList");

flipBoardButton.addEventListener("click", function() {
    boardFlipped = !boardFlipped;
    renderOrientation();
});
onePlayerToggle.addEventListener("change", updateModeLabel);

for (let radio of colorRadios) {
    radio.addEventListener("change", async function() {
        colorLocked = true;
        updateModeLabel();
        if (this.value == "white") {
            boardFlipped = false;
        } else {
            boardFlipped = true;
        }
        renderOrientation();
        await checkEngineMove();
    });
}

function renderOrientation() {
    let rowOrder = boardFlipped ? [0,1,2,3,4,5,6,7] : [7,6,5,4,3,2,1,0];
    let colOrder = boardFlipped ? [7,6,5,4,3,2,1,0] : [0,1,2,3,4,5,6,7];

    for (let row of rowOrder) {
        for (let col of colOrder) {
            let square = row * 8 + col;
            let div = squareDivs[square];

            board.appendChild(div);

            let oldLabels = div.querySelectorAll(".coordLabel");
            for (let label of oldLabels){
                label.remove();
            }

            let isLeftCol = (col == colOrder[0]);
            let isBottomRow = (row == rowOrder[rowOrder.length - 1]);

            if (isLeftCol) {
                let rankLabel = document.createElement("span");
                rankLabel.textContent = row + 1;
                rankLabel.classList.add("coordLabel", "rankLabel");
                div.appendChild(rankLabel);
            }
            if (isBottomRow) {
                let fileLabel = document.createElement("span");
                fileLabel.textContent = "abcdefgh"[col];
                fileLabel.classList.add("coordLabel", "fileLabel");
                div.appendChild(fileLabel);
            }
        }
    }
}

function updateModeLabel() {
    if (!onePlayerToggle.checked) {
        colorLocked = false;
        for (let radio of colorRadios) {
            radio.checked = false;
        }
    }

    colorChoice.classList.toggle("disabledOption", !onePlayerToggle.checked || colorLocked);
    colorChoice.classList.toggle("hidden", !onePlayerToggle.checked);
    autoFlipContainer.classList.toggle("hidden", onePlayerToggle.checked);
}

updateModeLabel();

function getHumanIsWhite() {
    let checked = document.querySelector('input[name="humanColor"]:checked');
    return checked ? checked.value == "white" : null;
}

async function checkEngineMove() {
    if (!colorLocked) return;
    let response = await fetch("/board");
    let data = await response.json();
    if (data.whiteToMove != getHumanIsWhite()) {
        await requestEngineMove();
    }
}

async function requestEngineMove() {
    let response = await fetch("/engineMove", { method: "POST" });
    let data = await response.json();
    addMoveToList(data.san, !data.whiteToMove);
    await loadBoard();
}

document.getElementById("newGameButton").addEventListener("click", async function() {
    await fetch("/newGame", { method: "POST" });
    moveTable.innerHTML = "";
    moveNumber = 1;
    currentRow = null;
    selectedSquare = null;
    clearHighlights();
    colorLocked = false;
    for (let radio of colorRadios) {
        radio.checked = false;
    }
    updateModeLabel();
    loadBoard();
    checkEngineMove();
});

function addMoveToList(san, isWhiteMove) {
    if (isWhiteMove) {
        currentRow = document.createElement("tr");

        let numberCell = document.createElement("td");
        numberCell.textContent = moveNumber + ".";
        currentRow.appendChild(numberCell);

        let whiteCell = document.createElement("td");
        whiteCell.textContent = san;
        currentRow.appendChild(whiteCell);

        let blackCell = document.createElement("td");
        currentRow.appendChild(blackCell);

        moveTable.appendChild(currentRow);
    } else {
        currentRow.children[2].textContent = san;
        moveNumber++;
    }

    moveList.scrollTop = moveList.scrollHeight;
}

function updateStatusBar(data) {
    let color = data.whiteToMove ? "White" : "Black";

    if (data.checkmate) {
        statusBar.textContent = "Checkmate - " + (data.whiteToMove ? "Black" : "White") + " Wins";
    } else if (data.stalemate) {
        statusBar.textContent = "Stalemate - Draw";
    } else if (data.inCheck) {
        statusBar.textContent = color + " in Check";
    } else {
        statusBar.textContent = color + " to move";
    }
}

function clearHighlights() {
    for (let div of squareDivs) {
        div.classList.remove("highlight");
        div.classList.remove("captureHighlight");
    }
}

function askForPromotion(moves, square) {
    return new Promise(function(resolve) {
        let overlay = document.getElementById("promotionOverlay");
        overlay.classList.remove("hidden");

        for (let i = 0; i < moves.length; i++) {
            let move = moves[i];
            let choice = document.createElement("img");
            choice.src = pieceImages[move.promotionPieceId];
            choice.classList.add("promotionChoice");

            choice.addEventListener("click", function() {
                overlay.classList.add("hidden");
                overlay.innerHTML = "";
                resolve(move.promotionPieceId);
            });
            overlay.appendChild(choice);
        }
    });
}

for (let row = 7; row >= 0; row--) {
    for (let col = 0; col < 8; col++) {
        let div = document.createElement("div");
        div.classList.add("square");

        if ((row + col) % 2 == 0) {
            div.classList.add("darkSquare");
        } else {
            div.classList.add("lightSquare");
        }

        board.appendChild(div);

        let square = row * 8 + col;
        squareDivs[square] = div;

        // CLICK HANDLER
        div.addEventListener("click", async function() {
            if (squareDivs[square].classList.contains("highlight") || squareDivs[square].classList.contains("captureHighlight")) {
                let matchingMoves = [];
                for (let move of currentLegalMoves) {
                    if (move.targetSquare == square) {
                        matchingMoves.push(move);
                    }
                }

                let promotionPieceId = 0;
                if (matchingMoves.length == 4) {
                    promotionPieceId = await askForPromotion(matchingMoves, square);
                }

                let response = await fetch("/makeMove", {
                    method: "POST",
                    body: JSON.stringify({
                        startSquare: selectedSquare,
                        targetSquare: square,
                        promotionPieceId: promotionPieceId
                    })
                });

                let data = await response.json();
                addMoveToList(data.san, selectedIsWhite);
                await loadBoard();
                clearHighlights();
                selectedSquare = null;

                if (colorLocked && data.whiteToMove != getHumanIsWhite()) {
                    await requestEngineMove();
                }
            } else {
                let response = await fetch("/legalMoves?square=" + square);
                let data = await response.json();

                clearHighlights();
                selectedSquare = square;
                currentLegalMoves = data.targets;

                let pieceImg = squareDivs[square].querySelector("img");
                if (!pieceImg) return;
                selectedIsWhite = pieceImg.src.includes("/w");
                
                for (let entry of data.targets) {
                    let childImgs = squareDivs[entry.targetSquare].querySelectorAll("img");
                    if (childImgs.length > 0) {
                        squareDivs[entry.targetSquare].classList.add("captureHighlight");
                    } else {
                        squareDivs[entry.targetSquare].classList.add("highlight");
                    }
                }
            }
        });
    } 
}

async function loadBoard() {
    let response = await fetch("/board");
    let data = await response.json();
    let autoflip = document.getElementById("autoFlip");

    for (let square = 0; square < data.pieces.length; square++) {
        let pieceImgs = squareDivs[square].querySelectorAll("img");
        for (let img of pieceImgs) {
            img.remove();
        }
    }

    for (let square = 0; square < data.pieces.length; square++) {
        let pieceId = data.pieces[square];
        if (pieceId != 0) {
            let img = document.createElement("img");
            img.src = pieceImages[pieceId];
            squareDivs[square].appendChild(img);
        }
    }

    if (autoflip.checked) {
        boardFlipped = !data.whiteToMove;
        renderOrientation();
    }

    updateStatusBar(data);
}


loadBoard();
renderOrientation();
checkEngineMove();