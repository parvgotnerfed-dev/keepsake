import {DatabaseSync} from 'node:sqlite'
export function storage() {
  const db=new DatabaseSync(':memory:')
  return {
    sql:{exec:(q,...args)=>db.prepare(q).all(...args)},
    transactionSync(fn) {
      db.exec('BEGIN')
      try {const result=fn(); db.exec('COMMIT');return result}
      catch(e){db.exec('ROLLBACK');throw e}
    },
    async deleteAll(){db.exec('DROP TABLE IF EXISTS items; DROP TABLE IF EXISTS auth')},
    async setAlarm(){}
  }
}
