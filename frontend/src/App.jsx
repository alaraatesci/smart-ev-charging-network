import { useEffect, useState } from 'react'
import './App.css'

function App() {
  const [showReservation, setShowReservation] = useState(false)
  const [reservations, setReservations] = useState([])

  useEffect(() => {
    fetch('http://localhost:8080/api/reservations/user/1')
      .then(response => response.json())
      .then(data => setReservations(data))
      .catch(error => console.error(error))
  }, []);

  const createReservation = async (event) => {
    event.preventDefault()

    const formData = new FormData(event.target)

    const reservation = {
      userId: 1,
      chargingPointId: Number(formData.get('chargingPointId')),
      startTime: formData.get('startTime'),
      endTime: formData.get('endTime')
    }

    try {
      const response = await fetch('http://localhost:8080/api/reservations', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json'
        },
        body: JSON.stringify(reservation)
      })

      if (!response.ok) {
        throw new Error('Reservation failed')
      }

      const data = await response.json()

      alert(`Reservation created successfully! ID: ${data.id}`)
      setReservations(current => [...current, data]); setShowReservation(false)
    } catch (error) {
      console.error(error)
      alert('Reservation could not be created.')
    }
  }

  const cancelReservation = async (id) => {
    try {
      const response = await fetch("http://localhost:8080/api/reservations/" + id + "/cancel", {
        method: "PUT"
      })

      if (!response.ok) {
        throw new Error("Cancel failed")
      }

      setReservations((current) =>
        current.map((reservation) =>
          reservation.id === id
            ? { ...reservation, status: "CANCELLED" }
            : reservation
        )
      )
    } catch (error) {
      console.error(error)
      alert("Reservation could not be cancelled.")
    }
  }

  return (
    <div className="app">
      <header className="navbar">
        <div className="logo">
          <span>⚡</span> SmartCharge
        </div>

        <nav>
          <a href="#stations">Charging Stations</a>
          <a href="#reservations">My Reservations</a>
          <a href="#history">History</a>
        </nav>

        <button className="login-btn">Login</button>
      </header>

      <main>
        <section className="hero-section">
          <div>
            <p className="eyebrow">SMART EV CHARGING NETWORK</p>
            <h1>
              Charge your car.
              <br />
              <span>Simple. Fast. Smart.</span>
            </h1>
            <p className="hero-text">
              Find available charging stations, reserve your charging point
              and manage your EV charging sessions easily.
            </p>

            <button
              className="primary-btn"
              onClick={() => setShowReservation(true)}
            >
              Reserve a Charging Point
            </button>
          </div>

          <div className="hero-card">
            <div className="car-icon">🚗</div>
            <div className="charging-icon">⚡</div>
            <h3>Ready to charge?</h3>
            <p>Find a nearby available charging point.</p>
          </div>
        </section>

        <section id="stations" className="stations-section">
          <div className="section-title">
            <div>
              <p className="eyebrow">AVAILABLE NOW</p>
              <h2>Charging Stations</h2>
            </div>
            <button className="secondary-btn">View All</button>
          </div>

          <div className="station-grid">
            <div className="station-card">
              <div className="station-top">
                <h3>Yeditepe University</h3>
                <span className="available">Available</span>
              </div>
              <p>📍 Istanbul, Ataşehir</p>
              <div className="station-info">
                <span>⚡ 22 kW</span>
                <span>🔌 Type 2</span>
                <span>₺8 / kWh</span>
              </div>
              <button
                className="reserve-btn"
                onClick={() => setShowReservation(true)}
              >
                Reserve
              </button>
            </div>

            <div className="station-card">
              <div className="station-top">
                <h3>Ataşehir Station</h3>
                <span className="available">Available</span>
              </div>
              <p>📍 Istanbul, Ataşehir</p>
              <div className="station-info">
                <span>⚡ 11 kW</span>
                <span>🔌 Type 2</span>
                <span>₺7 / kWh</span>
              </div>
              <button
                className="reserve-btn"
                onClick={() => setShowReservation(true)}
              >
                Reserve
              </button>
            </div>

            <div className="station-card unavailable-card">
              <div className="station-top">
                <h3>Kadıköy Station</h3>
                <span className="busy">Busy</span>
              </div>
              <p>📍 Istanbul, Kadıköy</p>
              <div className="station-info">
                <span>⚡ 22 kW</span>
                <span>🔌 Type 2</span>
                <span>₺9 / kWh</span>
              </div>
              <button className="disabled-btn">Currently Busy</button>
            </div>
          </div>
        </section>

        <section id="reservations" className="reservation-section">
          <div>
            <p className="eyebrow">YOUR ACTIVITY</p>
            <h2>My Reservations</h2>
            <div className="reservation-list">{reservations.length === 0 ? <p>No reservations yet.</p> : reservations.map((reservation) => (<div className="reservation-card" key={reservation.id}><div><h3>Reservation #{reservation.id}</h3><p>Charging Point {reservation.chargingPointId}</p><p>{reservation.startTime} - {reservation.endTime}</p></div><div><span className={reservation.status === "ACTIVE" ? "available" : "busy"}>{reservation.status}</span>{reservation.status === "ACTIVE" && <button className="reserve-btn" onClick={() => cancelReservation(reservation.id)}>Cancel</button>}</div></div>))}</div>\n          </div>
          <button
            className="primary-btn"
            onClick={() => setShowReservation(true)}
          >
            Make a Reservation
          </button>
        </section>
      </main>

      {showReservation && (
        <div className="modal-overlay">
          <form className="modal" onSubmit={createReservation}>
            <button
              className="close-btn"
              onClick={() => setShowReservation(false)}
            >
              ×
            </button>

            <p className="eyebrow">NEW RESERVATION</p>
            <h2>Reserve a Charging Point</h2>

            <label>Charging Station</label>
            <select name="chargingPointId" defaultValue="1">
              <option value="1">Yeditepe University</option>
              <option value="2">Ataşehir Station</option>
            </select>

            <label>Start Time</label>
            <input name="startTime" type="datetime-local" required />

            <label>End Time</label>
            <input name="endTime" type="datetime-local" required />

            <button
              className="primary-btn full-btn"
              type="submit"
            >
              Confirm Reservation
            </button>
          </form>
        </div>
      )}
    </div>
  )
}

export default App
